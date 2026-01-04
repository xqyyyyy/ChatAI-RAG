package com.chatai.utils;

import org.springframework.web.multipart.MultipartFile;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class FileUploadUtil {
    public static class UploadResult {
        public String fileName;
        public String fileUrl;
        public File file;
    }

    public static List<UploadResult> saveFiles(MultipartFile[] files, String uploadDir, String accessUrlPrefix) throws IOException {
        List<UploadResult> results = new ArrayList<>();
        if (files == null || files.length == 0) return results;
        File dir = new File(uploadDir);
        if (!dir.exists()) dir.mkdirs();
        for (MultipartFile file : files) {
            if (!file.isEmpty()) {
                String originalFilename = file.getOriginalFilename();
                String fileName = System.currentTimeMillis() + "_" + (originalFilename != null ? originalFilename : "file");
                File dest = new File(dir, fileName);
                file.transferTo(dest);
                UploadResult result = new UploadResult();
                result.fileName = fileName;
                result.fileUrl = accessUrlPrefix + fileName;
                result.file = dest;
                results.add(result);
            }
        }
        return results;
    }

    public static class UploadAndParseResult {
        public List<String> fileUrls;
        public String fileContent;
    }

    public static UploadAndParseResult saveFilesAndParseContent(
            MultipartFile[] files, String uploadDir, String accessUrlPrefix) {
        UploadAndParseResult result = new UploadAndParseResult();
        result.fileUrls = new ArrayList<>();
        StringBuilder fileContentBuilder = new StringBuilder();
        try {
            List<UploadResult> uploadResults = saveFiles(files, uploadDir, accessUrlPrefix);
            for (int i = 0; i < uploadResults.size(); i++) {
                UploadResult ur = uploadResults.get(i);
                result.fileUrls.add(ur.fileUrl);
                String content = FileParseUtil.parseText(ur.file);
                fileContentBuilder.append("\n\n[文件 ").append(files[i].getOriginalFilename()).append(" 内容开始]\n");
                fileContentBuilder.append(content);
                fileContentBuilder.append("\n[文件 ").append(files[i].getOriginalFilename()).append(" 内容结束]");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        result.fileContent = fileContentBuilder.toString();
        return result;
    }
} 