package com.wanshang.zhixue.api;

import com.wanshang.zhixue.data.AppPreferences;
import com.wanshang.zhixue.data.ChatMessage;
import com.wanshang.zhixue.util.ImageUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Official DeepSeek API client built on OkHttp 4 (Android 9 compatible).
 * Supports:
 * - /chat/completions with Bearer Token over HTTPS
 * - Multimodal vision input (image_url base64 data URI + detail)
 * - Thinking Mode (thinking: {type: enabled/disabled}, reasoning_effort, reasoning_content)
 * - SSE streaming & non-streaming responses with cancellation
 * - DeepSeek OCR fallback endpoint (/v1/tools/ocr)
 */
public class DeepSeekClient {

    private static final MediaType JSON_MEDIA = MediaType.get("application/json; charset=utf-8");
    private static final MediaType JPEG_MEDIA = MediaType.get("image/jpeg");

    private final OkHttpClient client;

    public interface StreamCallback {
        void onReasoningDelta(String delta);
        void onContentDelta(String delta);
        void onComplete(String fullContent, String fullReasoning);
        void onVisionUnsupported(String errorMessage);
        void onError(String errorMessage);
    }

    public interface SimpleCallback {
        void onSuccess(String text);
        void onError(String errorMessage);
    }

    public DeepSeekClient() {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(45, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();
    }

    private String validateHttpsUrl(String baseUrl) throws IllegalArgumentException {
        if (baseUrl == null || !baseUrl.trim().toLowerCase().startsWith("https://")) {
            throw new IllegalArgumentException("出于安全要求，API 接口地址必须使用 HTTPS 协议。");
        }
        String clean = baseUrl.trim();
        while (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length() - 1);
        }
        return clean;
    }

    public Call sendChat(String apiKey,
                         AppPreferences prefs,
                         List<ChatMessage> history,
                         String ocrExtractedOverride,
                         StreamCallback callback) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            callback.onError("尚未配置 DeepSeek API Key，请前往【设置】页面填写。");
            return null;
        }
        String baseUrl;
        try {
            baseUrl = validateHttpsUrl(prefs.getBaseUrl());
        } catch (IllegalArgumentException e) {
            callback.onError(e.getMessage());
            return null;
        }

        boolean stream = prefs.isStreamEnabled();
        JSONObject payload;
        try {
            payload = buildChatPayload(prefs, history, ocrExtractedOverride, stream);
        } catch (Exception e) {
            callback.onError("构造请求失败：" + e.getMessage());
            return null;
        }

        Request request = new Request.Builder()
                .url(baseUrl + "/chat/completions")
                .header("Authorization", "Bearer " + apiKey.trim())
                .header("Content-Type", "application/json")
                .header("Accept", stream ? "text/event-stream" : "application/json")
                .post(RequestBody.create(payload.toString(), JSON_MEDIA))
                .build();

        Call call = client.newCall(request);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call c, IOException e) {
                if (c.isCanceled()) {
                    callback.onError("已停止生成");
                } else {
                    callback.onError(ApiErrorMapper.mapException(e));
                }
            }

            @Override
            public void onResponse(Call c, Response response) {
                try (ResponseBody body = response.body()) {
                    if (!response.isSuccessful()) {
                        String errBody = body != null ? body.string() : "";
                        if (ApiErrorMapper.isVisionUnsupportedError(response.code(), errBody)) {
                            callback.onVisionUnsupported(ApiErrorMapper.mapHttpError(response.code(), errBody));
                        } else {
                            callback.onError(ApiErrorMapper.mapHttpError(response.code(), errBody));
                        }
                        return;
                    }
                    if (body == null) {
                        callback.onError("服务器返回空响应。");
                        return;
                    }
                    if (stream) {
                        parseSseStream(c, body, callback);
                    } else {
                        parseNonStreamResponse(body.string(), callback);
                    }
                } catch (IOException e) {
                    if (c.isCanceled()) {
                        callback.onError("已停止生成");
                    } else {
                        callback.onError(ApiErrorMapper.mapException(e));
                    }
                } catch (Exception e) {
                    callback.onError("解析响应失败：" + e.getMessage());
                }
            }
        });
        return call;
    }

    private JSONObject buildChatPayload(AppPreferences prefs,
                                        List<ChatMessage> history,
                                        String ocrExtractedOverride,
                                        boolean stream) throws Exception {
        JSONObject root = new JSONObject();
        root.put("model", prefs.getModel());
        root.put("stream", stream);
        root.put("max_tokens", prefs.getMaxTokens());

        JSONObject thinking = new JSONObject();
        if (prefs.isThinkingEnabled()) {
            thinking.put("type", "enabled");
            root.put("thinking", thinking);
            root.put("reasoning_effort", "high");
        } else {
            thinking.put("type", "disabled");
            root.put("thinking", thinking);
        }

        JSONArray messages = new JSONArray();

        // System message
        JSONObject sys = new JSONObject();
        sys.put("role", "system");
        sys.put("content", prefs.buildSystemPrompt());
        messages.put(sys);

        // Keep recent 10 turns to conserve watch memory & token budget
        int start = Math.max(0, history.size() - 10);
        String detail = prefs.getDeepSeekImageDetail();

        for (int i = start; i < history.size(); i++) {
            ChatMessage m = history.get(i);
            if (m.isStreaming) {
                continue;
            }
            JSONObject msgObj = new JSONObject();
            msgObj.put("role", m.role);

            boolean isLatestUser = (i == history.size() - 1) && ChatMessage.ROLE_USER.equals(m.role);
            List<String> imgPaths = ChatMessage.ROLE_USER.equals(m.role)
                    ? m.getExistingImagePaths()
                    : java.util.Collections.emptyList();
            boolean hasImg = !imgPaths.isEmpty();

            if (isLatestUser && ocrExtractedOverride != null && !ocrExtractedOverride.isEmpty()) {
                // OCR fallback mode: pass recognized text directly instead of image_url
                String combined = (m.content == null || m.content.trim().isEmpty())
                        ? "请根据以下 OCR 识别出的题目内容进行解答：\n" + ocrExtractedOverride
                        : m.content + "\n\n【图片 OCR 识别内容】：\n" + ocrExtractedOverride;
                msgObj.put("content", combined);
            } else if (hasImg && isLatestUser) {
                // Attach all captured images in order for multi-photo exam/reading passages
                JSONArray parts = new JSONArray();
                JSONObject textPart = new JSONObject();
                textPart.put("type", "text");
                String defaultPrompt = imgPaths.size() > 1
                        ? "以下共 " + imgPaths.size() + " 张图片是同一道大题或试卷的不同部分（按拍摄顺序排列），请结合所有图片内容完整识别题目并按规定格式解答。如有缺失或模糊请明确指出。"
                        : "请识别这张图片中的题目并按规定格式解答。如果图片模糊或题目不完整，请明确提示我重拍。";
                String promptText = (m.content == null || m.content.trim().isEmpty())
                        ? defaultPrompt
                        : (imgPaths.size() > 1 ? "（共附带 " + imgPaths.size() + " 张按顺序拍摄的题目图片）\n" + m.content : m.content);
                textPart.put("text", promptText);
                parts.put(textPart);

                int attachedCount = 0;
                for (String path : imgPaths) {
                    String b64 = ImageUtils.fileToBase64(new File(path));
                    if (b64 != null) {
                        JSONObject imgPart = new JSONObject();
                        imgPart.put("type", "image_url");
                        JSONObject imgUrlObj = new JSONObject();
                        imgUrlObj.put("url", "data:image/jpeg;base64," + b64);
                        imgUrlObj.put("detail", detail);
                        imgPart.put("image_url", imgUrlObj);
                        parts.put(imgPart);
                        attachedCount++;
                    }
                }
                if (attachedCount > 0) {
                    msgObj.put("content", parts);
                } else {
                    msgObj.put("content", m.content);
                }
            } else {
                String text = m.content;
                if (hasImg && (text == null || text.trim().isEmpty())) {
                    text = imgPaths.size() > 1
                            ? "[已上传 " + imgPaths.size() + " 张题目图片]"
                            : "[已上传一道题目图片]";
                }
                msgObj.put("content", text != null ? text : "");
            }
            messages.put(msgObj);
        }

        root.put("messages", messages);
        return root;
    }

    private void parseSseStream(Call call, ResponseBody body, StreamCallback callback) throws Exception {
        StringBuilder fullContent = new StringBuilder();
        StringBuilder fullReasoning = new StringBuilder();

        BufferedReader reader = new BufferedReader(
                new InputStreamReader(body.byteStream(), StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            if (call.isCanceled()) {
                return;
            }
            line = line.trim();
            if (line.isEmpty() || line.startsWith(":")) {
                // Ignore empty lines and DeepSeek SSE ": keep-alive" comments
                continue;
            }
            if (!line.startsWith("data:")) {
                continue;
            }
            String data = line.substring(5).trim();
            if ("[DONE]".equals(data)) {
                break;
            }
            JSONObject chunk = new JSONObject(data);
            JSONArray choices = chunk.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                continue;
            }
            JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
            if (delta == null) {
                continue;
            }
            if (!delta.isNull("reasoning_content")) {
                String r = delta.optString("reasoning_content", "");
                if (!r.isEmpty()) {
                    fullReasoning.append(r);
                    callback.onReasoningDelta(r);
                }
            }
            if (!delta.isNull("content")) {
                String c = delta.optString("content", "");
                if (!c.isEmpty()) {
                    fullContent.append(c);
                    callback.onContentDelta(c);
                }
            }
        }
        callback.onComplete(fullContent.toString(), fullReasoning.toString());
    }

    private void parseNonStreamResponse(String rawJson, StreamCallback callback) throws Exception {
        JSONObject root = new JSONObject(rawJson.trim());
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) {
            callback.onError("模型未返回有效回答。");
            return;
        }
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) {
            callback.onError("模型返回格式异常。");
            return;
        }
        String reasoning = message.isNull("reasoning_content") ? "" : message.optString("reasoning_content", "");
        String content = message.isNull("content") ? "" : message.optString("content", "");
        if (!reasoning.isEmpty()) {
            callback.onReasoningDelta(reasoning);
        }
        if (!content.isEmpty()) {
            callback.onContentDelta(content);
        }
        callback.onComplete(content, reasoning);
    }

    /**
     * Fallback OCR using DeepSeek official /v1/tools/ocr endpoint.
     */
    public Call recognizeImageWithOcr(String apiKey,
                                      String baseUrlInput,
                                      File imageFile,
                                      SimpleCallback callback) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            callback.onError("未配置 API Key");
            return null;
        }
        String baseUrl;
        try {
            baseUrl = validateHttpsUrl(baseUrlInput);
        } catch (IllegalArgumentException e) {
            callback.onError(e.getMessage());
            return null;
        }

        RequestBody multipart = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("purpose", "text_recognition")
                .addFormDataPart("file", imageFile.getName(),
                        RequestBody.create(imageFile, JPEG_MEDIA))
                .build();

        Request request = new Request.Builder()
                .url(baseUrl + "/v1/tools/ocr")
                .header("Authorization", "Bearer " + apiKey.trim())
                .post(multipart)
                .build();

        Call call = client.newCall(request);
        call.enqueue(new Callback() {
            @Override
            public void onFailure(Call c, IOException e) {
                callback.onError("OCR 识别失败：" + ApiErrorMapper.mapException(e));
            }

            @Override
            public void onResponse(Call c, Response response) {
                try (ResponseBody body = response.body()) {
                    String raw = body != null ? body.string().trim() : "";
                    if (!response.isSuccessful()) {
                        callback.onError("OCR 接口报错：" + ApiErrorMapper.mapHttpError(response.code(), raw));
                        return;
                    }
                    JSONObject obj = new JSONObject(raw);
                    if (obj.has("error")) {
                        callback.onError("OCR 识别失败：" + obj.getJSONObject("error").optString("message", "未知错误"));
                        return;
                    }
                    JSONArray pages = obj.optJSONArray("pages");
                    StringBuilder sb = new StringBuilder();
                    if (pages != null) {
                        for (int i = 0; i < pages.length(); i++) {
                            String pageText = pages.getJSONObject(i).optString("text", "").trim();
                            if (!pageText.isEmpty()) {
                                if (sb.length() > 0) sb.append("\n");
                                sb.append(pageText);
                            }
                        }
                    }
                    if (sb.length() == 0) {
                        callback.onError("OCR 未识别到清晰文字，请重新对焦拍摄。");
                    } else {
                        callback.onSuccess(sb.toString());
                    }
                } catch (Exception e) {
                    callback.onError("OCR 解析失败：" + e.getMessage());
                }
            }
        });
        return call;
    }

    /**
     * Lightweight API connectivity test.
     */
    public Call testConnection(String apiKey, String baseUrlInput, String model, SimpleCallback callback) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            callback.onError("请先填写 API Key");
            return null;
        }
        String baseUrl;
        try {
            baseUrl = validateHttpsUrl(baseUrlInput);
        } catch (IllegalArgumentException e) {
            callback.onError(e.getMessage());
            return null;
        }

        try {
            JSONObject root = new JSONObject();
            root.put("model", model);
            root.put("stream", false);
            root.put("max_tokens", 16);
            JSONObject thinking = new JSONObject();
            thinking.put("type", "disabled");
            root.put("thinking", thinking);

            JSONArray msgs = new JSONArray();
            JSONObject u = new JSONObject();
            u.put("role", "user");
            u.put("content", "回复OK");
            msgs.put(u);
            root.put("messages", msgs);

            Request req = new Request.Builder()
                    .url(baseUrl + "/chat/completions")
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(root.toString(), JSON_MEDIA))
                    .build();

            Call call = client.newCall(req);
            call.enqueue(new Callback() {
                @Override
                public void onFailure(Call c, IOException e) {
                    callback.onError(ApiErrorMapper.mapException(e));
                }

                @Override
                public void onResponse(Call c, Response response) {
                    try (ResponseBody body = response.body()) {
                        String raw = body != null ? body.string() : "";
                        if (!response.isSuccessful()) {
                            callback.onError(ApiErrorMapper.mapHttpError(response.code(), raw));
                        } else {
                            callback.onSuccess("连接成功！模型 " + model + " 响应正常。");
                        }
                    } catch (IOException e) {
                        callback.onError(ApiErrorMapper.mapException(e));
                    }
                }
            });
            return call;
        } catch (Exception e) {
            callback.onError("测试请求异常：" + e.getMessage());
            return null;
        }
    }
}
