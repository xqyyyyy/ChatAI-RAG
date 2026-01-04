# RAG 检索增强生成完整流程详解

## 一、知识库构建阶段（离线处理）

### 1. 文档上传入口
**位置**: `KnowledgeController.uploadKnowledge()`

```java
@PostMapping("/upload")
public Result uploadKnowledge(@RequestParam("file") MultipartFile file, ...)
```

**流程**:
1. 接收用户上传的文件（PDF、Word、TXT等）
2. 保存文件到本地文件系统（`uploadDir`）
3. 创建 `Knowledge` 实体，保存文件元信息到 `knowledge` 表
   - file_name: 原始文件名
   - file_url: 文件访问URL
   - file_size: 文件大小
   - file_type: 文件类型
   - upload_time: 上传时间
4. 调用 `processAndSaveChunks()` 进行文档处理和向量化

---

### 2. 文档解析与分块
**位置**: `KnowledgeServiceImpl.processAndSaveChunks()`

#### 2.1 PDF 文件处理
```java
// 使用 PDFBox 按页提取文本
PDDocument document = PDDocument.load(file);
PDFTextStripper stripper = new PDFTextStripper();
for (int i = 1; i <= pageCount; i++) {
    stripper.setStartPage(i);
    stripper.setEndPage(i);
    String text = stripper.getText(document).trim();
    
    // 每页按 1000 字符分块
    int chunkSize = 1000;
    for (int j = 0; j < totalChunks; j++) {
        String chunkText = text.substring(start, end);
        // 创建 KnowledgeChunk，设置 pageNum 和 chunkIndex
    }
}
```

**分块策略**:
- **PDF**: 按页提取 → 每页按 1000 字符分块
- **Word (.docx)**: 按段落提取 → 每个非空段落为一个分块
- **Word (.doc)**: 按段落提取 → 每个非空段落为一个分块
- **TXT**: 按 1000 字符固定长度分块

**分块元信息**:
- `file_id`: 关联知识库文件ID
- `content`: 分块文本内容
- `page_num`: 页码（PDF）
- `section`: 段落标识（Word/TXT）
- `chunk_index`: 分块序号

---

### 3. 向量化（Embedding）
**位置**: `EmbeddingUtil.getEmbeddingByBaidu()`

**流程**:
```java
// 调用百度千帆 Embedding API
String url = "https://aip.baidubce.com/rpc/2.0/ai_custom/v1/wenxinworkshop/embeddings/" + model;
// 发送文本，获取向量
List<Float> vector = getEmbeddingByBaidu(chunkText, apiKey, model);
// 将向量序列化为 JSON 字符串存储
chunk.setEmbedding(new ObjectMapper().writeValueAsString(vector));
```

**技术细节**:
- **API**: 百度千帆 Embedding API (`embedding-v1` 模型)
- **向量维度**: 根据模型返回（通常 384 或 1024 维）
- **存储格式**: JSON 字符串存储在 `knowledge_chunk.embedding` 字段
- **异常处理**: 如果向量化失败，设置 `embedding = "[]"`，后续检索会跳过

---

### 4. 存储到数据库
**位置**: `KnowledgeServiceImpl.saveChunks()`

**存储结构**:
```sql
CREATE TABLE knowledge_chunk (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    file_id BIGINT NOT NULL,           -- 关联知识库文件
    content TEXT NOT NULL,              -- 分块文本内容
    page_num INT,                      -- 页码（PDF）
    section VARCHAR(100),              -- 段落标识
    chunk_index INT,                   -- 分块序号
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
    embedding TEXT,                    -- 向量（JSON格式）
    FOREIGN KEY (file_id) REFERENCES knowledge(id) ON DELETE CASCADE
);
```

**批量插入**: 使用 MyBatis Plus 逐条插入分块数据

---

## 二、查询检索阶段（在线处理）

### 5. 用户查询向量化
**位置**: `KnowledgeServiceImpl.searchRelevantChunks()`

```java
// 将用户问题转换为向量
List<Float> queryVec = EmbeddingUtil.getEmbeddingByBaidu(query, baiduApiKey, baiduEmbeddingModel);
```

**特点**:
- 使用相同的 Embedding 模型，确保向量空间一致
- 查询向量与知识分块向量在同一向量空间中

---

### 6. 向量相似度检索
**位置**: `KnowledgeServiceImpl.searchRelevantChunks()`

#### 6.1 全量检索策略
```java
// 从数据库加载所有知识分块
List<KnowledgeChunk> allChunks = chunkMapper.selectList(null);

// 遍历所有分块，计算相似度
for (KnowledgeChunk chunk : allChunks) {
    // 1. 反序列化 embedding JSON → List<Float>
    List<Float> chunkVec = parseEmbedding(chunk.getEmbedding());
    
    // 2. 计算余弦相似度
    double sim = cosineSimilarity(queryVec, chunkVec);
    
    // 3. 记录分块和相似度
    scored.add(new KnowledgeChunkScore(chunk, sim));
}
```

**注意**: 当前实现是**全量检索**，适合中小规模知识库（< 10万条），大规模需要优化为向量数据库（如 Milvus、Pinecone）

---

#### 6.2 余弦相似度计算
**位置**: `KnowledgeServiceImpl.cosineSimilarity()`

```java
private double cosineSimilarity(List<Float> v1, List<Float> v2) {
    // 计算向量点积
    double dot = 0;
    for (int i = 0; i < v1.size(); i++) {
        dot += v1.get(i) * v2.get(i);
    }
    
    // 计算向量模长
    double norm1 = sqrt(sum(v1²));
    double norm2 = sqrt(sum(v2²));
    
    // 余弦相似度 = 点积 / (模长1 × 模长2)
    return dot / (norm1 * norm2);
}
```

**相似度范围**: [-1, 1]，值越大越相似

---

#### 6.3 Top-N 筛选
```java
// 按相似度降序排序
scored.sort((a, b) -> Double.compare(b.similarity, a.similarity));

// 动态 Top-N 调整
int dynamicTopN = topN > 0 ? topN : Math.max(5, Math.min(20, totalChunks / 100));

// 相似度阈值过滤（< 0.2 认为不相关）
if (scored.isEmpty() || scored.get(0).similarity < 0.2) {
    return new ArrayList<>();  // 没有足够相关的知识片段
}

// 取 Top-N
for (int i = 0; i < Math.min(dynamicTopN, scored.size()); i++) {
    result.add(scored.get(i).chunk);
}
```

**筛选策略**:
- **相似度阈值**: 0.2（低于此值认为不相关）
- **动态 Top-N**: 默认 5，最大 20，根据知识库规模自适应
- **排序**: 按相似度降序，取最相关的 N 条

---

### 7. 构建增强 Prompt
**位置**: `ChatController.knowledgeCustomerServiceChat()`

#### 7.1 知识片段格式化
```java
StringBuilder knowledgeBuilder = new StringBuilder();
if (chunks.isEmpty()) {
    knowledgeBuilder.append("\n\n知识库里没有相关信息，你不应该根据自己的知识回答。\n");
} else {
    knowledgeBuilder.append("\n\n【知识库片段参考】\n");
    for (KnowledgeChunk chunk : chunks) {
        // 获取文件名
        Knowledge knowledge = knowledgeService.getKnowledgeById(chunk.getFileId());
        String fileName = knowledge.getFileName();
        
        // 拼接来源信息
        knowledgeBuilder.append("[来源: ")
            .append(fileName)
            .append(chunk.getSection() != null ? " " + chunk.getSection() : "")
            .append(chunk.getPageNum() != null ? " 第" + chunk.getPageNum() + "页" : "")
            .append("] ");
        
        // 拼接内容
        knowledgeBuilder.append(chunk.getContent()).append("\n");
    }
}
```

**格式示例**:
```
【知识库片段参考】
[来源: 产品手册.docx 第1段] 蓝牙耳机采用最新的降噪技术...
[来源: 产品手册.docx 第3段] 产品型号为BT-2024，支持蓝牙5.0...
[来源: 价格表.pdf 第2页] 蓝牙耳机售价199元，库存58件...
```

---

#### 7.2 最终 Prompt 组装
```java
String basePrompt = PromptConstant.KNOWLEDGE;  // 知识库智能客服 Prompt
String finalPrompt = basePrompt + knowledgeBuilder + "\n用户问题：" + message;
```

**Prompt 结构**:
1. **Base Prompt**: 定义 Agent 角色、约束、输出格式
   - Role: 知识库智能客服
   - Constraints: 仅根据知识库回答，禁止编造
   - OutputFormat: 答案正文与参考资料分离
2. **知识片段**: 检索到的相关分块（带来源信息）
3. **用户问题**: 原始查询

**完整 Prompt 示例**:
```
- Role: 知识库智能客服
- Constraints: 回答必须仅根据知识库提供的资料生成...

【知识库片段参考】
[来源: 产品手册.docx 第1段] 蓝牙耳机采用最新的降噪技术...
[来源: 产品手册.docx 第3段] 产品型号为BT-2024...

用户问题：蓝牙耳机的型号是什么？
```

---

### 8. 大模型生成回答
**位置**: `ChatModelUtil.streamChat()`

```java
return chatClient.prompt(finalPrompt)
    .options(options)
    .user(userMessage)
    .advisors(advisorSpec ->
        advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
    .stream()
    .content()
    .map(content -> String.format("data: %s\n\n", content))
    .concatWith(Flux.just("data:[DONE]\n\n"));
```

**技术实现**:
- **模型**: Qwen3-8B（通过 ModelScope API）
- **流式输出**: Reactor Flux + SSE（Server-Sent Events）
- **参数配置**:
  - `maxTokens`: 2048（默认）
  - `temperature`: 0.8（默认）
  - `topP`: 0.7（默认）
- **数据格式**: `data: {content}\n\n` + `data:[DONE]\n\n`

---

## 三、完整流程图

```
┌─────────────────────────────────────────────────────────────┐
│                   知识库构建阶段（离线）                        │
└─────────────────────────────────────────────────────────────┘

1. 文档上传
   └─> KnowledgeController.uploadKnowledge()
       ├─> 保存文件到本地
       └─> 创建 Knowledge 记录

2. 文档解析与分块
   └─> KnowledgeServiceImpl.processAndSaveChunks()
       ├─> PDF: PDFBox 按页提取 → 1000字符分块
       ├─> Word: POI 按段落提取
       └─> TXT: 1000字符固定分块

3. 向量化
   └─> EmbeddingUtil.getEmbeddingByBaidu()
       ├─> 调用百度千帆 Embedding API
       └─> 获取向量（List<Float>）

4. 存储
   └─> KnowledgeServiceImpl.saveChunks()
       └─> 保存到 knowledge_chunk 表
           ├─> content: 文本内容
           └─> embedding: 向量（JSON格式）

┌─────────────────────────────────────────────────────────────┐
│                   查询检索阶段（在线）                         │
└─────────────────────────────────────────────────────────────┘

5. 用户查询
   └─> ChatController.knowledgeCustomerServiceChat()
       └─> message: "蓝牙耳机的型号是什么？"

6. 查询向量化
   └─> EmbeddingUtil.getEmbeddingByBaidu(query)
       └─> queryVec: [0.123, -0.456, ...]

7. 向量检索
   └─> KnowledgeServiceImpl.searchRelevantChunks()
       ├─> 加载所有 knowledge_chunk
       ├─> 计算每个分块与查询的余弦相似度
       ├─> 按相似度排序
       ├─> 过滤相似度 < 0.2 的分块
       └─> 取 Top-N（默认5条）

8. 构建 Prompt
   └─> ChatController.knowledgeCustomerServiceChat()
       ├─> Base Prompt（Agent角色定义）
       ├─> 知识片段（带来源信息）
       └─> 用户问题

9. 生成回答
   └─> ChatModelUtil.streamChat()
       ├─> 调用 Qwen3-8B 模型
       ├─> 流式输出（SSE）
       └─> 返回最终答案

```

---

## 四、关键技术点总结

### 1. 分块策略
- **PDF**: 按页 + 1000字符固定分块
- **Word**: 按段落（语义完整）
- **分块大小**: 1000字符（平衡检索精度和上下文长度）

### 2. 向量化
- **API**: 百度千帆 Embedding API
- **模型**: `embedding-v1`
- **存储**: JSON 字符串（便于序列化/反序列化）

### 3. 检索算法
- **相似度计算**: 余弦相似度
- **检索策略**: 全量检索（适合中小规模）
- **阈值过滤**: 0.2（过滤低相关性结果）
- **Top-N**: 动态调整（5-20条）

### 4. Prompt 工程
- **结构**: Base Prompt + 知识片段 + 用户问题
- **来源标注**: 文件名 + 页码/段落
- **约束**: 仅根据知识库回答，禁止编造

### 5. 流式响应
- **技术**: Reactor Flux + SSE
- **格式**: `data: {content}\n\n` + `data:[DONE]\n\n`
- **优势**: 实时输出，提升用户体验

---

## 五、性能优化建议

### 当前实现的局限性
1. **全量检索**: 所有分块加载到内存，计算量大
2. **数据库存储**: JSON 字符串存储向量，检索效率低

### 优化方向
1. **向量数据库**: 使用 Milvus、Pinecone、Qdrant 等专业向量数据库
2. **索引优化**: 建立向量索引（HNSW、IVF-Flat等）
3. **分页检索**: 大规模知识库使用分页 + 向量检索
4. **缓存机制**: 缓存常见查询的检索结果
5. **异步处理**: 文档上传和向量化异步处理，提升响应速度

---

## 六、代码文件索引

| 功能 | 文件路径 | 关键方法 |
|------|---------|---------|
| 文档上传 | `KnowledgeController.java` | `uploadKnowledge()` |
| 文档解析分块 | `KnowledgeServiceImpl.java` | `processAndSaveChunks()` |
| 向量化 | `EmbeddingUtil.java` | `getEmbeddingByBaidu()` |
| 向量检索 | `KnowledgeServiceImpl.java` | `searchRelevantChunks()` |
| 相似度计算 | `KnowledgeServiceImpl.java` | `cosineSimilarity()` |
| Prompt构建 | `ChatController.java` | `knowledgeCustomerServiceChat()` |
| 流式生成 | `ChatModelUtil.java` | `streamChat()` |

