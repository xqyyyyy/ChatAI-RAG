package com.chatai.utils;

import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.sax.BodyContentHandler;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.ParseContext;
import org.xml.sax.SAXException;
import org.apache.tika.exception.TikaException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

public class FileParseUtil {
    public static String parseText(File file) {
        if (file == null || !file.exists()) return "[文件内容暂不支持预览]";
        try (FileInputStream fis = new FileInputStream(file)) {
            AutoDetectParser parser = new AutoDetectParser();
            BodyContentHandler handler = new BodyContentHandler(-1);
            Metadata metadata = new Metadata();
            ParseContext context = new ParseContext();
            parser.parse(fis, handler, metadata, context);
            String content = handler.toString();
            if (content == null || content.trim().isEmpty()) {
                return "[文件内容暂不支持预览]";
            }
            return content;
        } catch (IOException | TikaException | SAXException e) {
            return "[文件内容暂不支持预览]";
        }
    }

    public static String buildPromptWithFileUrls(String basePrompt, java.util.List<String> fileUrls, String uploadDir) {
        if (fileUrls == null || fileUrls.isEmpty()) return basePrompt;
        StringBuilder sb = new StringBuilder(basePrompt == null ? "" : basePrompt);
        for (String url : fileUrls) {
            String fileName = url.substring(url.lastIndexOf("/") + 1);
            String content;
            try {
                java.nio.file.Path path = java.nio.file.Paths.get(uploadDir, fileName);
                java.io.FileInputStream fis = new java.io.FileInputStream(path.toFile());
                org.apache.tika.parser.AutoDetectParser parser = new org.apache.tika.parser.AutoDetectParser();
                org.apache.tika.sax.BodyContentHandler handler = new org.apache.tika.sax.BodyContentHandler(-1);
                org.apache.tika.metadata.Metadata metadata = new org.apache.tika.metadata.Metadata();
                org.apache.tika.parser.ParseContext context = new org.apache.tika.parser.ParseContext();
                parser.parse(fis, handler, metadata, context);
                content = handler.toString();
                fis.close();
                if (content == null || content.trim().isEmpty()) {
                    content = "[文件内容暂不支持预览]";
                }
            } catch (Exception e) {
                content = "[文件内容暂不支持预览]";
            }
            sb.append("\n\n[文件 ").append(fileName).append(" 内容开始]\n");
            sb.append(content);
            sb.append("\n[文件 ").append(fileName).append(" 内容结束]");
        }
        return sb.toString();
    }
} 