package com.chatai.entity;

import com.baomidou.mybatisplus.annotation.TableName;

@TableName("chat_message_files")
public class ChatMessageFile {
    private Long id;
    private String conversationId;
    private Long chatMessageId;
    private String fileUrl;
    private String fileName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }

    public Long getChatMessageId() { return chatMessageId; }
    public void setChatMessageId(Long chatMessageId) { this.chatMessageId = chatMessageId; }

    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    @Override
    public String toString() {
        return "ChatMessageFile{" +
                "id=" + id +
                ", conversationId='" + conversationId + '\'' +
                ", chatMessageId=" + chatMessageId +
                ", fileUrl='" + fileUrl + '\'' +
                ", fileName='" + fileName + '\'' +
                '}';
    }
}