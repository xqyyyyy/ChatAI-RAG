package com.chatai.service.impl;

import com.chatai.entity.Knowledge;
import com.chatai.entity.KnowledgeChunk;
import com.chatai.mapper.KnowledgeMapper;
import com.chatai.mapper.KnowledgeChunkMapper;
import com.chatai.service.KnowledgeService;
import org.springframework.stereotype.Service;
import com.chatai.util.EmbeddingUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import com.chatai.service.ProductParamService;
import com.chatai.util.FileParamParserUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ai.chat.client.ChatClient;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.sax.BodyContentHandler;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.ParseContext;
import org.springframework.ai.chat.prompt.ChatOptions;
import java.util.stream.Collectors;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import java.util.ArrayList;
import org.xml.sax.SAXException;
import org.apache.tika.exception.TikaException;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.Map;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.usermodel.Range;
import org.apache.poi.hwpf.usermodel.Paragraph;

@Service
public class KnowledgeServiceImpl implements KnowledgeService {
    private final KnowledgeMapper knowledgeMapper;
    private final KnowledgeChunkMapper chunkMapper;
    @Value("${baidu.embedding.api-key}")
    private String baiduApiKey;
    @Value("${baidu.embedding.model:embedding-v1}")
    private String baiduEmbeddingModel;
    @Autowired
    private ProductParamService productParamService;
    @Autowired
    private ChatClient chatClient;

    public KnowledgeServiceImpl(KnowledgeMapper knowledgeMapper, KnowledgeChunkMapper chunkMapper) {
        this.knowledgeMapper = knowledgeMapper;
        this.chunkMapper = chunkMapper;
    }

    @Override
    public int saveKnowledge(Knowledge knowledge) {
        return knowledgeMapper.insert(knowledge);
    }

    @Override
    public List<Knowledge> getAllKnowledge() {
        return knowledgeMapper.selectList(null);
    }

    @Override
    public Knowledge getKnowledgeById(Long id) {
        return knowledgeMapper.selectById(id);
    }

    @Override
    public int deleteKnowledgeById(Long id) {
        System.out.println("正在删除id为"+id+"的知识库文件");
        return knowledgeMapper.deleteById(id);
    }

    @Override
    public int updateDescription(Long id, String description) {
        Knowledge knowledge = knowledgeMapper.selectById(id);
        if (knowledge != null) {
            knowledge.setDescription(description);
            return knowledgeMapper.updateById(knowledge);
        }
        return 0;
    }

    @Override
    public int saveChunks(List<KnowledgeChunk> chunks) {
        System.out.println("[saveChunks] 待插入分块数量: " + (chunks == null ? 0 : chunks.size()));
        int count = 0;
        for (KnowledgeChunk chunk : chunks) {
            System.out.println("[saveChunks] 插入分块: fileId=" + chunk.getFileId() + ", chunkIndex=" + chunk.getChunkIndex());
            count += chunkMapper.insert(chunk);
        }
        System.out.println("[saveChunks] 实际插入分块数量: " + count);
        return count;
    }

    @Override
    public List<KnowledgeChunk> getChunksByFileId(Long fileId) {
        return chunkMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<KnowledgeChunk>().eq("file_id", fileId));
    }

    @Override
    public void processAndSaveChunks(File file, String fileName, Long fileId) throws Exception {
        List<KnowledgeChunk> chunkList = new ArrayList<>();
        if (fileName.toLowerCase().endsWith(".pdf")) {
            PDDocument document = PDDocument.load(file);
            PDFTextStripper stripper = new PDFTextStripper();
            int pageCount = document.getNumberOfPages();
            System.out.println("[processAndSaveChunks] PDF页数: " + pageCount);
            for (int i = 1; i <= pageCount; i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                String text = stripper.getText(document).trim();
                System.out.println("[processAndSaveChunks] page=" + i + ", text.length=" + (text == null ? -1 : text.length()) + ", text=\"" + (text == null ? "null" : text.replaceAll("\\s+", " ").substring(0, Math.min(50, text.length()))) + "...\"");
                if (!text.isEmpty()) {
                    int chunkSize = 1000;
                    int totalChunks = (text.length() + chunkSize - 1) / chunkSize;
                    for (int j = 0; j < totalChunks; j++) {
                        int start = j * chunkSize;
                        int end = Math.min(text.length(), (j + 1) * chunkSize);
                        String chunkText = text.substring(start, end);
                        KnowledgeChunk chunk = new KnowledgeChunk();
                        chunk.setFileId(fileId);
                        chunk.setContent(chunkText);
                        chunk.setPageNum(i);
                        chunk.setChunkIndex(j + 1);
                        try {
                            System.out.println("[processAndSaveChunks] 生成embedding: page=" + i + ", chunkIndex=" + (j+1) + ", chunkText.length=" + chunkText.length() + ", chunkText=\"" + chunkText.replaceAll("\\s+", " ").substring(0, Math.min(50, chunkText.length())) + "...\"");
                            List<Float> vector = com.chatai.util.EmbeddingUtil.getEmbeddingByBaidu(chunkText, baiduApiKey, baiduEmbeddingModel);
                            System.out.println("[processAndSaveChunks] embedding vector: " + (vector == null ? "null" : ("size=" + vector.size() + ", first10=" + vector.subList(0, Math.min(10, vector.size())))));
                            chunk.setEmbedding(new ObjectMapper().writeValueAsString(vector));
                        } catch (Exception e) {
                            System.out.println("[processAndSaveChunks] embedding生成失败: " + e.getMessage());
                            e.printStackTrace();
                            chunk.setEmbedding("[]");
                        }
                        chunkList.add(chunk);
                    }
                } else {
                    System.out.println("[processAndSaveChunks] page=" + i + " 内容为空，跳过embedding");
                }
            }
            document.close();
        } else if (fileName.toLowerCase().endsWith(".docx")) {
            XWPFDocument doc = new XWPFDocument(new FileInputStream(file));
            int chunkIndex = 0; // 只对非空段落递增
            System.out.println("[processAndSaveChunks] Word段落数: " + doc.getParagraphs().size());
            for (XWPFParagraph para : doc.getParagraphs()) {
                String text = para.getText().trim();
                if (!text.isEmpty()) {
                    chunkIndex++; // 只对非空段落递增
                    KnowledgeChunk chunk = new KnowledgeChunk();
                    chunk.setFileId(fileId);
                    chunk.setContent(text);
                    chunk.setSection("第" + chunkIndex + "段");
                    chunk.setChunkIndex(chunkIndex);
                    try {
                        System.out.println("[processAndSaveChunks] 生成embedding: 段落=" + chunkIndex);
                        List<Float> vector = com.chatai.util.EmbeddingUtil.getEmbeddingByBaidu(text, baiduApiKey, baiduEmbeddingModel);
                        chunk.setEmbedding(new ObjectMapper().writeValueAsString(vector));
                    } catch (Exception e) {
                        System.out.println("[processAndSaveChunks] embedding生成失败: " + e.getMessage());
                        chunk.setEmbedding("[]");
                    }
                    chunkList.add(chunk);
                }
            }
            doc.close();
        } else if (fileName.toLowerCase().endsWith(".doc")) {
            // 处理doc文件（Word 97-2003）
            HWPFDocument doc = new HWPFDocument(new FileInputStream(file));
            Range range = doc.getRange();
            int chunkIndex = 0;
            System.out.println("[processAndSaveChunks] DOC段落数: " + range.numParagraphs());
            for (int i = 0; i < range.numParagraphs(); i++) {
                Paragraph para = range.getParagraph(i);
                String text = para.text().trim();
                if (!text.isEmpty()) {
                    chunkIndex++;
                    KnowledgeChunk chunk = new KnowledgeChunk();
                    chunk.setFileId(fileId);
                    chunk.setContent(text);
                    chunk.setSection("第" + chunkIndex + "段");
                    chunk.setChunkIndex(chunkIndex);
                    try {
                        System.out.println("[processAndSaveChunks] 生成embedding: 段落=" + chunkIndex);
                        List<Float> vector = com.chatai.util.EmbeddingUtil.getEmbeddingByBaidu(text, baiduApiKey, baiduEmbeddingModel);
                        chunk.setEmbedding(new ObjectMapper().writeValueAsString(vector));
                    } catch (Exception e) {
                        System.out.println("[processAndSaveChunks] embedding生成失败: " + e.getMessage());
                        chunk.setEmbedding("[]");
                    }
                    chunkList.add(chunk);
                }
            }
            doc.close();
        } else if (fileName.toLowerCase().endsWith(".txt")) {
            // 处理txt文件
            String text = new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8).trim();
            int chunkSize = 1000;
            int totalChunks = (text.length() + chunkSize - 1) / chunkSize;
            for (int j = 0; j < totalChunks; j++) {
                int start = j * chunkSize;
                int end = Math.min(text.length(), (j + 1) * chunkSize);
                String chunkText = text.substring(start, end);
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setFileId(fileId);
                chunk.setContent(chunkText);
                chunk.setSection("第" + (j + 1) + "段");
                chunk.setChunkIndex(j + 1);
                try {
                    System.out.println("[processAndSaveChunks] 生成embedding: txt chunkIndex=" + (j+1));
                    List<Float> vector = com.chatai.util.EmbeddingUtil.getEmbeddingByBaidu(chunkText, baiduApiKey, baiduEmbeddingModel);
                    chunk.setEmbedding(new ObjectMapper().writeValueAsString(vector));
                } catch (Exception e) {
                    System.out.println("[processAndSaveChunks] embedding生成失败: " + e.getMessage());
                    chunk.setEmbedding("[]");
                }
                chunkList.add(chunk);
            }
        } else {
            System.out.println("[processAndSaveChunks] 不支持的文件类型: " + fileName);
            throw new IllegalArgumentException("仅支持PDF和Word文件");
        }
        System.out.println("[processAndSaveChunks] 分块完成, 分块数: " + chunkList.size());
        saveChunks(chunkList);
        System.out.println("[processAndSaveChunks] 分块入库完成");
    }

    @Override
    public List<KnowledgeChunk> searchRelevantChunks(String query, int topN) throws Exception {
        System.out.println("[RAG] 用户问题: " + query);
        List<Float> queryVec = EmbeddingUtil.getEmbeddingByBaidu(query, baiduApiKey, baiduEmbeddingModel);
        System.out.println("[RAG] query embedding 长度: " + (queryVec != null ? queryVec.size() : 0));
        List<KnowledgeChunk> allChunks = chunkMapper.selectList(null);
        System.out.println("[RAG] 知识分块总数: " + allChunks.size());
        // 自适应topN
        int totalChunks = allChunks.size();
        int dynamicTopN = topN > 0 ? topN : Math.max(5, Math.min(20, totalChunks / 100));
        System.out.println("[RAG] 动态topN: " + dynamicTopN);
        List<KnowledgeChunkScore> scored = new ArrayList<>();
        for (KnowledgeChunk chunk : allChunks) {
            if (chunk.getEmbedding() == null || chunk.getEmbedding().isEmpty()) {
                System.out.println("[RAG] 分块ID=" + chunk.getId() + " embedding为空，跳过");
                continue;
            }
            List<?> chunkVecRaw;
            List<Float> chunkVec = new ArrayList<>();
            try {
                chunkVecRaw = new ObjectMapper().readValue(chunk.getEmbedding(), List.class);
                for (Object o : chunkVecRaw) {
                    if (o instanceof Number) {
                        chunkVec.add(((Number) o).floatValue());
                    } else {
                        System.out.println("[RAG] 分块ID=" + chunk.getId() + " embedding元素类型异常: " + o);
                    }
                }
            } catch (Exception e) {
                System.out.println("[RAG] 分块ID=" + chunk.getId() + " embedding反序列化失败: " + e.getMessage());
                continue;
            }
            if (chunkVec.size() != queryVec.size()) {
                System.out.println("[RAG] 分块ID=" + chunk.getId() + " embedding长度与query不一致，跳过");
                continue;
            }
            double sim = cosineSimilarity(queryVec, chunkVec);
            System.out.println("[RAG] 分块ID=" + chunk.getId() + " 相似度=" + sim + " 内容前30字: " + (chunk.getContent() != null ? chunk.getContent().substring(0, Math.min(30, chunk.getContent().length())) : ""));
            scored.add(new KnowledgeChunkScore(chunk, sim));
        }
        scored.sort((a, b) -> Double.compare(b.similarity, a.similarity));
        List<KnowledgeChunk> result = new ArrayList<>();
        if (scored.isEmpty() || scored.get(0).similarity < 0.2) {
            // 没有足够相关的知识片段
            return new ArrayList<>();
        }
        for (int i = 0; i < Math.min(dynamicTopN, scored.size()); i++) {
            System.out.println("[RAG] Top" + (i+1) + " 相似度: " + scored.get(i).similarity + " 内容前50字: " + (scored.get(i).chunk.getContent() != null ? scored.get(i).chunk.getContent().substring(0, Math.min(50, scored.get(i).chunk.getContent().length())) : ""));
            result.add(scored.get(i).chunk);
        }
        return result;
    }

    // 余弦相似度
    private double cosineSimilarity(List<Float> v1, List<Float> v2) {
        if (v1 == null || v2 == null || v1.size() != v2.size()) return -1;
        double dot = 0, norm1 = 0, norm2 = 0;
        for (int i = 0; i < v1.size(); i++) {
            double a = v1.get(i);
            double b = v2.get(i);
            dot += a * b;
            norm1 += a * a;
            norm2 += b * b;
        }
        if (norm1 == 0 || norm2 == 0) return -1;
        return dot / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }

    // 内部类用于排序
    private static class KnowledgeChunkScore {
        KnowledgeChunk chunk;
        double similarity;
        KnowledgeChunkScore(KnowledgeChunk c, double s) { this.chunk = c; this.similarity = s; }
    }

    @Override
    public void parseAndSaveProductParamsIfNeeded(File file, String fileName, Long fileId) {
        if (!fileName.contains("产品")) return;
        try {
            // 1. 用Tika提取文件文本
            String content;
            try (FileInputStream fis = new FileInputStream(file)) {
                AutoDetectParser parser = new AutoDetectParser();
                BodyContentHandler handler = new BodyContentHandler(-1);
                Metadata metadata = new Metadata();
                ParseContext context = new ParseContext();
                parser.parse(fis, handler, metadata, context);
                content = handler.toString();
            } catch (IOException | TikaException | SAXException e) {
                System.out.println("[产品参数] 文件内容提取失败: " + e.getMessage());
                return;
            }
            // 2. 构造prompt让AI输出JSON数组，每个产品为一个对象
            String prompt = "请从下述产品资料中提取所有产品，每个产品输出为一个JSON对象，包含所有参数，多个产品用JSON数组返回。例如：\n[\n  {\"产品编号\":\"P001\",\"产品名称\":\"蓝牙耳机\",\"类别\":\"数码\",\"单价\":\"199\",\"库存数量\":\"58\",\"描述\":[\"降噪功能\",\"续航10小时\"]},\n  ...\n]\n只输出JSON，不要输出其他内容。\n内容如下：\n" + content;
            ChatOptions options = ChatOptions.builder()
                .maxTokens(2048)
                .temperature(0.2)
                .topP(0.7)
                .build();
            String aiResult = chatClient.prompt(prompt)
                .options(options)
                .user("参数抽取")
                .stream()
                .content()
                .collect(Collectors.joining())
                .block();
            // 3. 解析AI返回的JSON数组
            List<com.chatai.entity.ProductParam> params = new ArrayList<>();
            try {
                List<Map<String, Object>> products = new com.fasterxml.jackson.databind.ObjectMapper().readValue(aiResult, new TypeReference<List<Map<String, Object>>>(){});
                for (Map<String, Object> prod : products) {
                    String productId = prod.getOrDefault("产品编号", "").toString();
                    String productName = prod.getOrDefault("产品名称", "").toString();
                    for (Map.Entry<String, Object> entry : prod.entrySet()) {
                        String key = entry.getKey();
                        if (key.equals("产品编号") || key.equals("产品名称")) continue;
                        Object valueObj = entry.getValue();
                        if (valueObj instanceof List) {
                            for (Object v : (List<?>) valueObj) {
                                com.chatai.entity.ProductParam param = new com.chatai.entity.ProductParam();
                                param.setFileId(fileId);
                                param.setProductId(productId);
                                param.setProductName(productName);
                                param.setParamName(key);
                                param.setParamValue(v != null ? v.toString() : "");
                                param.setCreatedTime(java.time.LocalDateTime.now());
                                params.add(param);
                            }
                        } else {
                            com.chatai.entity.ProductParam param = new com.chatai.entity.ProductParam();
                            param.setFileId(fileId);
                            param.setProductId(productId);
                            param.setProductName(productName);
                            param.setParamName(key);
                            param.setParamValue(valueObj != null ? valueObj.toString() : "");
                            param.setCreatedTime(java.time.LocalDateTime.now());
                            params.add(param);
                        }
                    }
                }
            } catch (Exception e) {
                System.out.println("[产品参数] AI返回内容解析失败: " + e.getMessage());
            }
            if (!params.isEmpty()) {
                productParamService.saveBatch(params);
                System.out.println("[产品参数] AI解析并保存成功，参数数量: " + params.size());
            } else {
                System.out.println("[产品参数] AI未解析到参数");
            }
        } catch (Exception e) {
            System.out.println("[产品参数] AI解析或保存失败: " + e.getMessage());
        }
    }

    @Override
    public boolean isProductParamQueryAI(String message) {
        String prompt = "请判断下述用户问题是否是在查询产品参数（如型号、价格、库存、参数、编号、类别、单价、描述等），如果是请只返回true，否则只返回false。\n用户问题：" + message;
        ChatOptions options = ChatOptions.builder()
            .maxTokens(8)
            .temperature(0.0)
            .topP(0.7)
            .build();
        String aiResult = chatClient.prompt(prompt)
            .options(options)
            .user("意图判断")
            .stream()
            .content()
            .collect(Collectors.joining())
            .block();
        return aiResult != null && aiResult.trim().toLowerCase().startsWith("true");
    }

    @Override
    public List<Knowledge> filterKnowledge(String fileName, String fileType, String description, java.time.LocalDateTime startTime, java.time.LocalDateTime endTime) {
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Knowledge> wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
        if (fileName != null && !fileName.trim().isEmpty()) {
            wrapper.like("file_name", fileName);
        }
        if (fileType != null && !fileType.trim().isEmpty() && !"全部".equals(fileType)) {
            wrapper.eq("file_type", fileType);
        }
        if (description != null && !description.trim().isEmpty()) {
            wrapper.like("description", description);
        }
        if (startTime != null) {
            wrapper.ge("upload_time", startTime);
        }
        if (endTime != null) {
            wrapper.le("upload_time", endTime);
        }
        return knowledgeMapper.selectList(wrapper);
    }

    @Override
    public void deleteAllKnowledge() {
        knowledgeMapper.delete(null);
    }

    @Override
    public int updateFileName(Long id, String fileName) {
        Knowledge knowledge = knowledgeMapper.selectById(id);
        if (knowledge != null) {
            knowledge.setFileName(fileName);
            return knowledgeMapper.updateById(knowledge);
        }
        return 0;
    }
} 