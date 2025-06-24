package com.chatai.service.impl;

import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentReader;
import org.springframework.ai.reader.ExtractedTextFormatter;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamSource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.xml.sax.SAXException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.List;

@Service
public class DocumentProcessingService {


    public List<Document> processDocument(MultipartFile file) throws IOException {
        // 使用 Tika 解析文档内容
        String content = parseWithTika(file);

        // 创建 Spring AI Document 对象
        Document document = new Document(content);

        // 文本分割处理
        TokenTextSplitter textSplitter = new TokenTextSplitter();
        return textSplitter.apply(Collections.singletonList(document));
    }

    private String parseWithTika(MultipartFile file) throws IOException {
        try (InputStream inputStream = file.getInputStream()) {
            Parser parser = new AutoDetectParser();
            BodyContentHandler handler = new BodyContentHandler(-1); // -1 表示不限制输出长度
            Metadata metadata = new Metadata();
            ParseContext context = new ParseContext();

            parser.parse(inputStream, handler, metadata, context);
            return handler.toString();
        } catch (TikaException | SAXException e) {
            throw new IOException("Failed to parse document with Tika", e);
        }
    }
}