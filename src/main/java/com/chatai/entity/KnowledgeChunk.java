package com.chatai.entity;

import java.time.LocalDateTime;

public class KnowledgeChunk {
    private Long id;
    private Long fileId;
    private String content;
    private Integer pageNum; // PDF用
    private String section;  // Word用
    private Integer chunkIndex;
    private LocalDateTime createTime;
    private String embedding;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }
    public Integer getChunkIndex() { return chunkIndex; }
    public void setChunkIndex(Integer chunkIndex) { this.chunkIndex = chunkIndex; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getEmbedding() { return embedding; }
    public void setEmbedding(String embedding) { this.embedding = embedding; }
} 