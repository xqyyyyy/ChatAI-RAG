package com.chatai.service;

import com.chatai.entity.Knowledge;
import com.chatai.entity.KnowledgeChunk;

import java.util.List;
import java.io.File;

public interface KnowledgeService {
    int saveKnowledge(Knowledge knowledge);
    List<Knowledge> getAllKnowledge();
    Knowledge getKnowledgeById(Long id);
    int deleteKnowledgeById(Long id);
    int updateDescription(Long id, String description);
    int saveChunks(List<KnowledgeChunk> chunks);
    List<KnowledgeChunk> getChunksByFileId(Long fileId);
    void processAndSaveChunks(File file, String fileName, Long fileId) throws Exception;
    /**
     * 基于embedding向量检索最相关的知识分块
     */
    List<KnowledgeChunk> searchRelevantChunks(String query, int topN) throws Exception;
    /**
     * 如果文件名包含"产品"，则解析参数并存储
     */
    void parseAndSaveProductParamsIfNeeded(File file, String fileName, Long fileId);
    /**
     * 用AI判断是否为产品参数查询意图
     */
    boolean isProductParamQueryAI(String message);
    /**
     * 多条件筛选知识库文件
     */
    List<Knowledge> filterKnowledge(String fileName, String fileType, String description, java.time.LocalDateTime startTime, java.time.LocalDateTime endTime);
    /**
     * 一键删除所有知识库文件
     */
    void deleteAllKnowledge();
    /**
     * 更新知识库文件名
     */
    int updateFileName(Long id, String fileName);
} 