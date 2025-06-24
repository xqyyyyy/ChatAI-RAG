package com.chatai.util;

import com.chatai.entity.ProductParam;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.*;
import java.time.LocalDateTime;
import java.util.*;

public class FileParamParserUtil {
    // 解析入口
    public static List<ProductParam> parseParams(File file, Long fileId) throws IOException {
        String name = file.getName().toLowerCase();
        if (name.endsWith(".xls") || name.endsWith(".xlsx")) {
            return parseExcel(file, fileId);
        } else if (name.endsWith(".doc") || name.endsWith(".docx")) {
            return parseWord(file, fileId);
        } else if (name.endsWith(".pdf")) {
            return parsePdf(file, fileId);
        }
        return Collections.emptyList();
    }

    // 解析Excel
    private static List<ProductParam> parseExcel(File file, Long fileId) throws IOException {
        List<ProductParam> params = new ArrayList<>();
        try (InputStream is = new FileInputStream(file)) {
            Workbook workbook = file.getName().endsWith(".xlsx") ? new XSSFWorkbook(is) : new HSSFWorkbook(is);
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();
            if (!rowIterator.hasNext()) return params;
            Row headerRow = rowIterator.next();
            List<String> headers = new ArrayList<>();
            for (Cell cell : headerRow) {
                headers.add(cell.getStringCellValue());
            }
            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();
                for (int i = 0; i < headers.size(); i++) {
                    Cell cell = row.getCell(i);
                    String value = cell != null ? cell.toString() : "";
                    ProductParam param = new ProductParam();
                    param.setFileId(fileId);
                    param.setParamName(headers.get(i));
                    param.setParamValue(value);
                    param.setCreatedTime(LocalDateTime.now());
                    params.add(param);
                }
            }
        }
        return params;
    }

    // 解析Word
    private static List<ProductParam> parseWord(File file, Long fileId) throws IOException {
        List<ProductParam> params = new ArrayList<>();
        String name = file.getName().toLowerCase();
        if (name.endsWith(".docx")) {
            try (FileInputStream fis = new FileInputStream(file);
                 XWPFDocument doc = new XWPFDocument(fis)) {
                for (XWPFParagraph para : doc.getParagraphs()) {
                    String text = para.getText();
                    extractParamsFromText(text, fileId, params);
                }
            }
        } else if (name.endsWith(".doc")) {
            try (FileInputStream fis = new FileInputStream(file);
                 HWPFDocument doc = new HWPFDocument(fis)) {
                WordExtractor extractor = new WordExtractor(doc);
                for (String text : extractor.getParagraphText()) {
                    extractParamsFromText(text, fileId, params);
                }
            }
        }
        return params;
    }

    // 解析PDF
    private static List<ProductParam> parsePdf(File file, Long fileId) throws IOException {
        List<ProductParam> params = new ArrayList<>();
        try (PDDocument document = PDDocument.load(file)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            extractParamsFromText(text, fileId, params);
        }
        return params;
    }

    // 简单参数提取：假设格式为"参数名: 参数值"
    private static void extractParamsFromText(String text, Long fileId, List<ProductParam> params) {
        if (text == null) return;
        String[] lines = text.split("\\r?\\n");
        for (String line : lines) {
            int idx = line.indexOf(":");
            if (idx > 0 && idx < line.length() - 1) {
                String name = line.substring(0, idx).trim();
                String value = line.substring(idx + 1).trim();
                ProductParam param = new ProductParam();
                param.setFileId(fileId);
                param.setParamName(name);
                param.setParamValue(value);
                param.setCreatedTime(LocalDateTime.now());
                params.add(param);
            }
        }
    }
} 