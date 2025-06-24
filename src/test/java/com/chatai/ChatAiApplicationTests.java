package com.chatai;

import com.chatai.mapper.ChatMessagesMapper;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@SpringBootTest
class ChatAiApplicationTests {

    @Autowired
    private ChatMessagesMapper chatMessagesMapper;

    @Test
    void contextLoads() {
    }

}
