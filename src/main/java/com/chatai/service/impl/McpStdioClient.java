package com.chatai.service.impl;

import java.io.*;

public class McpStdioClient {
    private final Process process;
    private final BufferedWriter writer;
    private final BufferedReader reader;

    public McpStdioClient(String pythonPath, String scriptPath) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(pythonPath, scriptPath);
        pb.redirectErrorStream(true);
        this.process = pb.start();
        this.writer = new BufferedWriter(new OutputStreamWriter(process.getOutputStream()));
        this.reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
    }

    // 发送MCP请求，获取响应（需按MCP协议格式封装/解析）
    public String send(String mcpRequest) throws IOException {
        writer.write(mcpRequest);
        writer.flush();
        // 这里需要根据MCP协议的消息分隔符读取完整响应
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line).append("\n");
            // 假设fastmcp每条消息以空行分隔
            if (line.trim().isEmpty()) break;
        }
        return sb.toString();
    }

    public void close() throws IOException {
        writer.close();
        reader.close();
        process.destroy();
    }
} 