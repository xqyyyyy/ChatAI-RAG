package com.chatai.controller;

import com.chatai.mapper.ChatMessagesMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;

import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;

import static com.chatai.utils.PromptConstant.REDNOTE;
import static com.chatai.utils.PromptConstant.SPELLINGERROR;
import com.chatai.service.ChatMessageFileService;
import org.springframework.beans.factory.annotation.Value;
import com.chatai.service.KnowledgeService;
import com.chatai.utils.PromptConstant;
import com.chatai.utils.FileUploadUtil;
import com.chatai.utils.FileParseUtil;
import com.chatai.utils.ChatModelUtil;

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

    private final ChatClient chatClient;
    private static final String END_MARKER = "data:[DONE]\n\n";
    private static final String DATA_EVENT_TEMPLATE = "data: %s\n\n";
    private final ChatMessageFileService chatMessageFileService;
    private final KnowledgeService knowledgeService;

    @Value("${file.upload-dir}")
    private String uploadDir;
    @Value("${file.access-url-prefix}")
    private String accessUrlPrefix;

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
        String finalPrompt = FileParseUtil.buildPromptWithFileUrls(prompt, fileUrls, uploadDir);
        return ChatModelUtil.streamChat(chatClient, finalPrompt, message, conversationId, options, DATA_EVENT_TEMPLATE, END_MARKER);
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
        // 2. 先处理本地上传文件：保存到本地、解析内容，收集fileUrls和内容
        List<String> fileUrls = new ArrayList<>();
        StringBuilder fileContentBuilder = new StringBuilder();
        if (files != null && files.length > 0) {
            FileUploadUtil.UploadAndParseResult uploadResult = FileUploadUtil.saveFilesAndParseContent(files, uploadDir, accessUrlPrefix);
            fileUrls = uploadResult.fileUrls;
            fileContentBuilder = new StringBuilder(uploadResult.fileContent);
        }
        final List<String> finalFileUrls = fileUrls;
        // 3. 处理知识库文件引用
        List<String> knowledgeUrls = new ArrayList<>();
        if (knowledgeFileUrls != null && !knowledgeFileUrls.isEmpty()) {
            try {
                knowledgeUrls = new com.fasterxml.jackson.databind.ObjectMapper().readValue(knowledgeFileUrls, java.util.List.class);
            } catch (Exception e) {
                // 解析失败忽略
            }
        }
        if (!knowledgeUrls.isEmpty()) {
            // 拼接知识库文件内容
            try {
                String knowledgeContent = FileParseUtil.buildPromptWithFileUrls("", knowledgeUrls, uploadDir);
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
        return ChatModelUtil.streamChat(chatClient, finalPrompt, message, conversationId, options, DATA_EVENT_TEMPLATE, END_MARKER)
                .doOnComplete(() -> {
                    // AI流式响应结束后再回查消息id并插入文件表
                    if (files != null && files.length > 0) {
                        chatMessageFileService.saveFilesAfterAIResponse(conversationId, message, files, finalFileUrls, accessUrlPrefix);
                    }
                })
                .doOnError(e -> {
                    System.out.println("[调试] sendWithFiles发生异常: " + e.getMessage());
                    e.printStackTrace();
                });
    }

    @PostMapping(value = "/knowledge-cs", produces = "text/event-stream;charset=UTF-8")
    public Flux<String> knowledgeCustomerServiceChat(
            @RequestParam(required = false, defaultValue = "你好") String message,
            @RequestParam(required = false, defaultValue = "1") String conversationId,
            @RequestParam(required = false) String prompt,
            @RequestParam(required = false, defaultValue = "2048") Integer max_tokens,
            @RequestParam(required = false, defaultValue = "0.8") Double temperature,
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
        if (chunks == null || chunks.isEmpty()) {
            knowledgeBuilder.append("\n\n知识库里没有相关信息，你不应该根据自己的知识回答。\n");
        } else {
            knowledgeBuilder.append("\n\n【知识库片段参考】\n");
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
                    .append(chunk.getSection() != null ? " " + chunk.getSection() : "")
                    .append(chunk.getPageNum() != null ? " 第" + chunk.getPageNum() + "页" : "")
                    .append("] ");
                knowledgeBuilder.append(chunk.getContent());
                knowledgeBuilder.append("\n");
            }
        }
        String finalPrompt;
        if (chunks == null || chunks.isEmpty()) {
            // 没有相关知识库信息时，不拼接basePrompt
            finalPrompt = "用户问题：" +message+ "\n"+knowledgeBuilder ;
            System.out.println("finalPrompt: "+finalPrompt);
        } else {
            String basePrompt = (prompt != null && !prompt.trim().isEmpty()) ? prompt : PromptConstant.KNOWLEDGE;
            finalPrompt = basePrompt + knowledgeBuilder + "\n用户问题：" + message;
        }
        System.out.println("finalPrompt:"+ finalPrompt);
        // 3. 组装参数，调用大模型
        ChatOptions options = ChatOptions.builder()
                .maxTokens(max_tokens != null ? max_tokens : 1024)
                .temperature(temperature != null ? temperature : 0.95)
                .topP(top_p != null ? top_p : 0.7)
                .build();
        return ChatModelUtil.streamChat(chatClient, finalPrompt, message, conversationId, options, DATA_EVENT_TEMPLATE, END_MARKER);
    }
}