package com.chatai.controller;

import com.chatai.entity.IdAgent;
import com.chatai.entity.Result;
import com.chatai.mapper.ChatMessagesMapper;
import com.chatai.mapper.IdAgentMapper;
import com.chatai.service.impl.DocumentProcessingService;
import com.chatai.utils.MysqlChatMemory;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;

import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.document.Document;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.chatai.utils.PromptConstant.REDNOTE;
import static com.chatai.utils.PromptConstant.SPELLINGERROR;
import com.chatai.service.ChatMessageFileService;
import com.chatai.entity.ChatMessageFile;
import org.springframework.beans.factory.annotation.Value;
import java.nio.file.Files;
import java.nio.file.Paths;
import com.chatai.entity.ChatMessage;
import org.springframework.ai.chat.messages.MessageType;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.sax.BodyContentHandler;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.ParseContext;
import java.io.FileInputStream;
import org.xml.sax.SAXException;
import org.apache.tika.exception.TikaException;
import com.chatai.service.KnowledgeService;

/**
 * AI问答接口
 * @author CYJ
 * @version 2025/05/25 22:34
 * @className UserController
 **/
@RestController
@RequestMapping("/chat")
@RequiredArgsConstructor
public class ChatController {

    private final DocumentProcessingService documentProcessingService;

    private final ChatClient chatClient;

    private final MysqlChatMemory mysqlChatMemory;

    private static final String END_MARKER = "data:[DONE]\n\n";
    private static final String FILE_CONTENT_TEMPLATE = "\n\n[文件 %s 内容开始]\n%s\n[文件 %s 内容结束]";
    private static final String DATA_EVENT_TEMPLATE = "data: %s\n\n";
    private final ChatMessagesMapper chatMessagesMapper;
    private final IdAgentMapper idAgentMapper;
    private final ChatMessageFileService chatMessageFileService;
    private final KnowledgeService knowledgeService;

    @Value("${file.upload-dir}")
    private String uploadDir;
    @Value("${file.access-url-prefix}")
    private String accessUrlPrefix;

    /**
     * 处理上传文件并返回文本内容（支持多文件）
     */
    private String processUploadedFiles(MultipartFile[] files) throws IOException {
        if (files == null || files.length == 0) {
            return null;
        }

        List<String> contents = new ArrayList<>();
        for (MultipartFile file : files) {
            if (!file.isEmpty()) {
                String fileName = getFileName(file);
                List<Document> documents = documentProcessingService.processDocument(file);
                String fileContent = documents.stream()
                        .map(Document::getText)
                        .collect(Collectors.joining("\n\n"));
                // 使用文件名标记文件内容
                contents.add(String.format(FILE_CONTENT_TEMPLATE, fileName, fileContent, fileName));
            }
        }
        return String.join("\n\n", contents);
    }

    /**
     * 获取文件名（处理null情况）
     */
    private String getFileName(MultipartFile file) {
        String name = file.getOriginalFilename();
        return (name != null && !name.isEmpty()) ? name : "未命名文件";
    }

    /**
     * 构建带文件内容的提示词（支持多文件）
     */
    private String buildPromptWithFiles(String basePrompt, MultipartFile[] files) throws IOException {
        if (files == null || files.length == 0) {
            return basePrompt;
        }
        String allFileContent = processUploadedFiles(files);
        return (allFileContent != null && !allFileContent.isEmpty()) ?
                basePrompt + allFileContent :
                basePrompt;
    }

    /**
     * 通用流式响应生成方法（支持多文件）
     */
    private Flux<String> generateStreamResponse(String userMessage, String conversationId,
                                                String basePrompt, ChatOptions options,
                                                MultipartFile[] file) {
        try {
            String finalPrompt = buildPromptWithFiles(basePrompt, file);
            return chatClient.prompt(finalPrompt)
                    .options(options)
                    .user(userMessage)
                    .advisors(advisorSpec ->
                            advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
                    .stream()
                    .content()
                    .map(content -> String.format(DATA_EVENT_TEMPLATE, content))
                    .concatWith(Flux.just(END_MARKER));
        } catch (IOException e) {
            return Flux.error(new RuntimeException("文件处理失败: " + e.getMessage()));
        }
    }

    /**
     * 读取文件内容（通过url）
     */
    private String readFileContentByUrl(String fileUrl) throws IOException {
        // 假设fileUrl为http://localhost:8080/uploads/xxx，取最后的文件名
        String fileName = fileUrl.substring(fileUrl.lastIndexOf("/") + 1);
        java.nio.file.Path path = Paths.get(uploadDir, fileName);
        if (!Files.exists(path)) return "";
        return Files.readString(path);
    }

    /**
     * 构建带文件内容的提示词（通过url集合）
     */
    private String buildPromptWithFileUrls(String basePrompt, List<String> fileUrls) throws IOException {
        if (fileUrls == null || fileUrls.isEmpty()) return basePrompt;
        StringBuilder sb = new StringBuilder(basePrompt == null ? "" : basePrompt);
        for (String url : fileUrls) {
            String fileName = url.substring(url.lastIndexOf("/") + 1);
            String content;
            try {
                java.nio.file.Path path = Paths.get(uploadDir, fileName);
                FileInputStream fis = new FileInputStream(path.toFile());
                AutoDetectParser parser = new AutoDetectParser();
                BodyContentHandler handler = new BodyContentHandler(-1);
                Metadata metadata = new Metadata();
                ParseContext context = new ParseContext();
                parser.parse(fis, handler, metadata, context);
                content = handler.toString();
                fis.close();
                if (content == null || content.trim().isEmpty()) {
                    content = "[文件内容暂不支持预览]";
                }
            } catch (IOException | TikaException | SAXException e) {
                content = "[文件内容暂不支持预览]";
            }
            sb.append("\n\n[文件 ").append(fileName).append(" 内容开始]\n");
            sb.append(content);
            sb.append("\n[文件 ").append(fileName).append(" 内容结束]");
        }
        return sb.toString();
    }

    /**
     * 流式返回回答（改为接收文件url集合）
     */
    @PostMapping(value = "/generateStream", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> generateStream(@RequestParam(defaultValue = "你好") String message,
                                       @RequestParam(defaultValue = "1",required = false) String conversationId,
                                       @RequestParam(defaultValue = "你的名字是名字叫问鲤AI助手，是一个乐于解答各种问题的助手，你的任务是为用户提供专业、准确、有见地的建议。",required = false) String prompt,
                                       @RequestParam(defaultValue = "1024",required = false) Integer max_tokens,
                                       @RequestParam(defaultValue = "0.95",required = false) Double temperature,
                                       @RequestParam(defaultValue = "0.7",required = false) Double top_p,
                                       @RequestParam(required = false) List<String> fileUrls) {
        ChatOptions options = ChatOptions.builder()
                .maxTokens(max_tokens)
                .temperature(temperature)
                .topP(top_p)
                .build();
        IdAgent idAgent = new IdAgent(conversationId,IdAgent.agentType.custom,LocalDateTime.now());
        idAgentMapper.insertOrUpdate(idAgent);
        try {
            String finalPrompt = buildPromptWithFileUrls(prompt, fileUrls);
            return chatClient.prompt(finalPrompt)
                    .options(options)
                    .user(message)
                    .advisors(advisorSpec ->
                            advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
                    .stream()
                    .content()
                    .map(content -> String.format(DATA_EVENT_TEMPLATE, content))
                    .concatWith(Flux.just(END_MARKER));
        } catch (IOException e) {
            return Flux.error(new RuntimeException("文件处理失败: " + e.getMessage()));
        }
    }

    /**
     * 小红书文案生成器
     * @param message 用户消息
     * @param conversationId 会话id
     * @return
     */
    @PostMapping(value = "/generateRednote", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> generateRednote(@RequestParam(defaultValue = "帮我生成一篇广州美食推荐") String message,
                                        @RequestParam(defaultValue = "1",required = false) String conversationId,
                                        @RequestParam(required = false) MultipartFile[] file){

        ChatOptions options = ChatOptions.builder()
                .maxTokens(4096)
                .temperature(0.9)
                .topP(0.75)
                .build();
        IdAgent idAgent = new IdAgent(conversationId,IdAgent.agentType.rednote,LocalDateTime.now());
        idAgentMapper.insertOrUpdate(idAgent);
        return generateStreamResponse(message, conversationId, REDNOTE, options, file);

    }

    /**
     * 错别字检测
     * @param message 用户消息
     * @param conversationId 会话id
     * @return
     */
    @PostMapping(value = "/spellingErrorDetection", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> spellingErrorDetection(@RequestParam(defaultValue = "我懒羊羊地躺在床上") String message,
                                               @RequestParam(defaultValue = "1",required = false) String conversationId,
                                               @RequestParam(required = false) MultipartFile[] file){
        ChatOptions options = ChatOptions.builder()
                .maxTokens(4096)
                .temperature(0.9)
                .topP(0.75)
                .build();
        IdAgent idAgent = new IdAgent(conversationId,IdAgent.agentType.spelling, LocalDateTime.now());
        idAgentMapper.insertOrUpdate(idAgent);
        return generateStreamResponse(message, conversationId, SPELLINGERROR, options, file);
    }

    /**
     * 清空对话记录
     * @param conversationId
     * @return
     */
    @DeleteMapping("/clearConversation")
    public Result clearConversation(@RequestParam(defaultValue = "1",required = false) String conversationId) {
        if (conversationId != null && !conversationId.isEmpty()) {
            mysqlChatMemory.clear(conversationId);
            idAgentMapper.deleteAgentTypeById(conversationId);
            return Result.ok("会话 " + conversationId + " 已清空");
        }
        return Result.fail("未找到会话记录");
    }

    /**
     * 获取对应id对话记录
     * @param conversationId
     * @return
     */
    @GetMapping("/getConversation")
    public Result returnConversation(@RequestParam(defaultValue = "1",required = false) String conversationId) {
        if (conversationId == null || conversationId.isEmpty()) {
            return Result.fail("未找到会话记录");
        }
        // 1. 查所有消息
        List<ChatMessage> messages = chatMessagesMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ChatMessage>().eq("conversation_id", conversationId)
        );
        if (messages.isEmpty()) {
            return Result.ok(java.util.Collections.emptyList());
        }
        // 2. 查所有消息id
        List<Long> messageIds = messages.stream().map(ChatMessage::getId).collect(java.util.stream.Collectors.toList());
        // 3. 查所有文件
        List<ChatMessageFile> files = chatMessageFileService.getFilesByMessageIds(messageIds);
        // 4. 按消息id分组
        java.util.Map<Long, java.util.List<ChatMessageFile>> fileMap = files.stream()
            .collect(java.util.stream.Collectors.groupingBy(ChatMessageFile::getChatMessageId));
        // 5. 组装返回
        java.util.List<java.util.Map<String, Object>> result = new java.util.ArrayList<>();
        for (ChatMessage msg : messages) {
            java.util.Map<String, Object> item = new java.util.HashMap<>();
            item.put("id", msg.getId());
            item.put("type", msg.getMessageType());
            item.put("content", msg.getContent());
            item.put("time", msg.getCreatedAt());
            // 只返回文件名和url
            java.util.List<java.util.Map<String, Object>> fileList = new java.util.ArrayList<>();
            if (fileMap.containsKey(msg.getId())) {
                for (ChatMessageFile f : fileMap.get(msg.getId())) {
                    java.util.Map<String, Object> fitem = new java.util.HashMap<>();
                    fitem.put("fileName", f.getFileName());
                    fitem.put("fileUrl", f.getFileUrl());
                    fileList.add(fitem);
                }
            }
            item.put("files", fileList);
            result.add(item);
        }
        return Result.ok(result);
    }

    /**
     * 获取所有对话id
     * @return
     */
    @GetMapping("/conversations")
    public Result getAllConversationIds() {
        return Result.ok(chatMessagesMapper.getAllConversationIds());
    }

    /**
     * 代理类型查询
     * @param conversationId
     * @return
     */
    @GetMapping("/getAgentType")
    public Result getAgentType(@RequestParam String conversationId) {
        String agentType = idAgentMapper.getAgentTypeById(conversationId);
        if (agentType != null) {
            return Result.ok(agentType);
        }
        return Result.fail("未找到该会话的代理类型");
    }

    @PostMapping(value = "/sendWithFiles", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> sendWithFiles(
            @RequestParam(required = false, defaultValue = "你好") String message,
            @RequestParam(required = false, defaultValue = "1") String conversationId,
            @RequestParam(required = false, defaultValue = "你的名字是名字叫问鲤AI助手，是一个乐于解答各种问题的助手，你的任务是为用户提供专业、准确、有见地的建议。") String prompt,
            @RequestParam(required = false, defaultValue = "1024") Integer max_tokens,
            @RequestParam(required = false, defaultValue = "0.95") Double temperature,
            @RequestParam(required = false, defaultValue = "0.7") Double top_p,
            @RequestParam(defaultValue = "custom", required = false) String agentType,
            @RequestParam(required = false) MultipartFile[] files,
            @RequestParam(required = false) String knowledgeFileUrls
    ) {
        // 1. 保存消息（由AI框架自动调用ChatMemory.add）
        org.springframework.ai.chat.messages.UserMessage userMsg = new org.springframework.ai.chat.messages.UserMessage(message);
        //        mysqlChatMemory.add(conversationId, userMsg);
        // 2. 先处理本地上传文件：保存到本地、解析内容，收集fileUrls和内容
        List<String> fileUrls = new ArrayList<>();
        StringBuilder fileContentBuilder = new StringBuilder();
        if (files != null && files.length > 0) {
            for (MultipartFile file : files) {
                if (!file.isEmpty()) {
                    String originalFilename = file.getOriginalFilename();
                    String fileName = System.currentTimeMillis() + "_" + (originalFilename != null ? originalFilename : "file");
                    java.io.File dir = new java.io.File(uploadDir);
                    if (!dir.exists()) dir.mkdirs();
                    java.io.File dest = new java.io.File(dir, fileName);
                    try {
                        file.transferTo(dest);
                        String fileUrl = accessUrlPrefix + fileName;
                        fileUrls.add(fileUrl);
                        // 解析内容
                        String content;
                        try (java.io.FileInputStream fis = new java.io.FileInputStream(dest)) {
                            org.apache.tika.parser.AutoDetectParser parser = new org.apache.tika.parser.AutoDetectParser();
                            org.apache.tika.sax.BodyContentHandler handler = new org.apache.tika.sax.BodyContentHandler(-1);
                            org.apache.tika.metadata.Metadata metadata = new org.apache.tika.metadata.Metadata();
                            org.apache.tika.parser.ParseContext context = new org.apache.tika.parser.ParseContext();
                            parser.parse(fis, handler, metadata, context);
                            content = handler.toString();
                        } catch (Exception e) {
                            content = "[文件内容暂不支持预览]";
                        }
                        if (content == null || content.trim().isEmpty()) {
                            content = "[文件内容暂不支持预览]";
                        }
                        fileContentBuilder.append("\n\n[文件 ").append(originalFilename).append(" 内容开始]\n");
                        fileContentBuilder.append(content);
                        fileContentBuilder.append("\n[文件 ").append(originalFilename).append(" 内容结束]");
                    } catch (Exception e) {
                        // 文件保存或解析失败，跳过该文件
                        e.printStackTrace();
                    }
                }
            }
        }
        // 3. 处理知识库文件引用
        List<String> knowledgeUrls = new ArrayList<>();
        if (knowledgeFileUrls != null && !knowledgeFileUrls.isEmpty()) {
            try {
                // 假设前端传的是JSON数组字符串
                knowledgeUrls = new com.fasterxml.jackson.databind.ObjectMapper().readValue(knowledgeFileUrls, java.util.List.class);
            } catch (Exception e) {
                // 解析失败忽略
            }
        }
        if (!knowledgeUrls.isEmpty()) {
            // 拼接知识库文件内容
            try {
                String knowledgeContent = buildPromptWithFileUrls("", knowledgeUrls);
                fileContentBuilder.append(knowledgeContent);
            } catch (Exception e) {
                // 读取知识库文件失败
            }
        }
        // 4. 拼接prompt
        String basePrompt = prompt;
        if ("rednote".equals(agentType)) {
            basePrompt = REDNOTE;
        } else if ("spelling".equals(agentType)) {
            basePrompt = SPELLINGERROR;
        }
        String finalPrompt = basePrompt + fileContentBuilder.toString();
        if (finalPrompt == null || finalPrompt.trim().isEmpty()) {
            finalPrompt = "用户没有输入任何内容。";
        }
        // 5. 组装参数，调用大模型
        ChatOptions options = ChatOptions.builder()
                .maxTokens(max_tokens != null ? max_tokens : 1024)
                .temperature(temperature != null ? temperature : 0.95)
                .topP(top_p != null ? top_p : 0.7)
                .build();
        IdAgent idAgent = new IdAgent(conversationId, IdAgent.agentType.valueOf(agentType), java.time.LocalDateTime.now());
        idAgentMapper.insertOrUpdate(idAgent);
        Flux<String> result = chatClient.prompt(finalPrompt)
                .options(options)
                .user(message)
                .advisors(advisorSpec ->
                        advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
                .stream()
                .content()
                .map(content -> String.format(DATA_EVENT_TEMPLATE, content))
                .concatWith(Flux.just(END_MARKER))
                .doOnComplete(() -> {
                    // AI流式响应结束后再回查消息id并插入文件表
                    if (files != null && files.length > 0) {
                        ChatMessage savedMsg = chatMessagesMapper.selectLastByConversationIdAndContent(conversationId, message);
                        Long chatMessageId = savedMsg != null ? savedMsg.getId() : null;
                        if (chatMessageId != null) {
                            for (int i = 0; i < files.length; i++) {
                                MultipartFile file = files[i];
                                if (!file.isEmpty()) {
                                    String originalFilename = file.getOriginalFilename();
                                    String fileName = fileUrls.size() > i ? fileUrls.get(i).substring(fileUrls.get(i).lastIndexOf("/") + 1) : (System.currentTimeMillis() + "_" + (originalFilename != null ? originalFilename : "file"));
                                    String fileUrl = accessUrlPrefix + fileName;
                                    com.chatai.entity.ChatMessageFile chatMessageFile = new com.chatai.entity.ChatMessageFile();
                                    chatMessageFile.setConversationId(conversationId);
                                    chatMessageFile.setChatMessageId(chatMessageId);
                                    chatMessageFile.setFileUrl(fileUrl);
                                    chatMessageFile.setFileName(originalFilename);
                                    try {
                                        chatMessageFileService.saveFile(chatMessageFile);
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                }
                            }
                        }
                    }
                });
        return result;
    }

    @PostMapping(value = "/knowledge-cs", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> knowledgeCustomerServiceChat(
            @RequestParam(required = false, defaultValue = "你好") String message,
            @RequestParam(required = false, defaultValue = "1") String conversationId,
            @RequestParam(required = false, defaultValue = "你是知识库智能客服，请结合下方知识片段为用户提供专业、准确、有见地的问答。") String prompt,
            @RequestParam(required = false, defaultValue = "1024") Integer max_tokens,
            @RequestParam(required = false, defaultValue = "0.95") Double temperature,
            @RequestParam(required = false, defaultValue = "0.7") Double top_p,
            @RequestParam(required = false, defaultValue = "5") Integer topN
    ) {
        // 1. 检索知识片段
        List<com.chatai.entity.KnowledgeChunk> chunks = new ArrayList<>();
        try {
            chunks = knowledgeService.searchRelevantChunks(message, topN);
        } catch (Exception e) {
            // 检索失败可降级为空
        }
        // 2. 拼接知识片段到prompt
        StringBuilder knowledgeBuilder = new StringBuilder();
        if (!chunks.isEmpty()) {
            knowledgeBuilder.append("\n\n【知识库片段参考】\n");
            int idx = 1;
            for (com.chatai.entity.KnowledgeChunk chunk : chunks) {
                // 获取文件名
                String fileName = "";
                com.chatai.entity.Knowledge knowledge = knowledgeService.getKnowledgeById(chunk.getFileId());
                if (knowledge != null && knowledge.getFileName() != null) {
                    fileName = knowledge.getFileName();
                }
                // 拼接来源
                knowledgeBuilder.append("[来源: ")
                    .append(fileName)
                    .append(" ")
                    .append(chunk.getSection() != null ? chunk.getSection() : "")
                    .append("] ");
                knowledgeBuilder.append(chunk.getContent());
                knowledgeBuilder.append("\n");
                idx++;
            }
        }
        String finalPrompt = prompt + knowledgeBuilder.toString() + "\n用户问题：" + message;
        // 3. 组装参数，调用大模型
        ChatOptions options = ChatOptions.builder()
                .maxTokens(max_tokens != null ? max_tokens : 1024)
                .temperature(temperature != null ? temperature : 0.95)
                .topP(top_p != null ? top_p : 0.7)
                .build();
        IdAgent idAgent = new IdAgent(conversationId, IdAgent.agentType.custom, java.time.LocalDateTime.now());
        idAgentMapper.insertOrUpdate(idAgent);
        return chatClient.prompt(finalPrompt)
                .options(options)
                .user(message)
                .advisors(advisorSpec ->
                        advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
                .stream()
                .content()
                .map(content -> String.format(DATA_EVENT_TEMPLATE, content))
                .concatWith(Flux.just(END_MARKER));
    }
}