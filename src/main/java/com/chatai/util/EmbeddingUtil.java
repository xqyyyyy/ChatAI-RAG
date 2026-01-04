package com.chatai.util;

import okhttp3.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;

public class EmbeddingUtil {
    // 百度千帆API: accessToken 需先获取
    public static List<Float> getEmbeddingByBaidu(String text, String apiKey, String model) throws Exception {
        OkHttpClient client = new OkHttpClient.Builder().readTimeout(300, java.util.concurrent.TimeUnit.SECONDS).build();
        ObjectMapper mapper = new ObjectMapper();
        String url = "https://aip.baidubce.com/rpc/2.0/ai_custom/v1/wenxinworkshop/embeddings/" + model;
        Map<String, Object> param = new HashMap<>();
        param.put("input", Collections.singletonList(text));
        String json = mapper.writeValueAsString(param);
        RequestBody body = RequestBody.create(json, MediaType.parse("application/json"));
        Request request = new Request.Builder()
                .url(url)
                .post(body)
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + apiKey)
                .build();
        Response response = client.newCall(request).execute();
        String resp = response.body().string();
        Map map = mapper.readValue(resp, Map.class);
        List data = (List) map.get("data");
        if (data == null) throw new RuntimeException("Embedding API返回data为null, resp=" + resp);
        Map first = (Map) data.get(0);
        List<?> vector = (List<?>) first.get("embedding");
        List<Float> result = new ArrayList<>();
        for (Object d : vector) {
            if (d instanceof Number) {
                result.add(((Number) d).floatValue());
            }
        }
        return result;
    }
} 