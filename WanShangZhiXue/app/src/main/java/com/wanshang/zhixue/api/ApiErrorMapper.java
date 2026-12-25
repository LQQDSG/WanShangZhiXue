package com.wanshang.zhixue.api;

import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Locale;

import javax.net.ssl.SSLException;

public final class ApiErrorMapper {

    private ApiErrorMapper() {}

    public static String mapHttpError(int code, String rawBody) {
        String serverMsg = extractServerMessage(rawBody);
        switch (code) {
            case 400:
                if (isVisionUnsupportedError(code, rawBody)) {
                    return "当前所选模型不支持图片输入，请在设置中切换为 deepseek-flash，或启用 DeepSeek OCR 备用识别。";
                }
                return "请求参数错误 (400)" + (serverMsg.isEmpty() ? "" : "：" + serverMsg);
            case 401:
                return "API Key 无效或未授权 (401)，请在设置中检查您的 DeepSeek API Key。";
            case 402:
                return "DeepSeek 账户余额不足 (402)，请前往开放平台充值后再试。";
            case 404:
                return "接口地址或模型不存在 (404)，请检查 Base URL 与模型名称（推荐 deepseek-flash）。";
            case 408:
            case 504:
                return "请求超时 (" + code + ")，请检查手表网络或稍后重试。";
            case 429:
                return "请求频率达到上限 (429)，请稍等几秒再试。";
            case 500:
                return "DeepSeek 服务器内部错误 (500)，请稍后重试。";
            case 503:
                return "DeepSeek 服务器当前繁忙 (503)，请稍后重试。";
            default:
                return "请求失败 (HTTP " + code + ")" + (serverMsg.isEmpty() ? "" : "：" + serverMsg);
        }
    }

    public static boolean isVisionUnsupportedError(int code, String rawBody) {
        if (code != 400 && code != 422) {
            return false;
        }
        if (rawBody == null) {
            return false;
        }
        String lower = rawBody.toLowerCase(Locale.ROOT);
        return lower.contains("image_url")
                || lower.contains("vision")
                || lower.contains("multimodal")
                || lower.contains("unsupported content type")
                || lower.contains("does not support image");
    }

    public static String mapException(IOException e) {
        if (e == null) {
            return "网络请求失败，请检查网络连接。";
        }
        if (e instanceof SocketTimeoutException) {
            return "网络连接超时，手表信号较弱或服务器响应慢，请重试。";
        }
        if (e instanceof UnknownHostException) {
            return "无法连接到服务器，请检查手表 WiFi 或 4G 网络。";
        }
        if (e instanceof SSLException) {
            return "HTTPS 安全连接失败，请检查手表系统日期时间是否正确。";
        }
        String msg = e.getMessage();
        if (msg != null && (msg.contains("Canceled") || msg.contains("Socket closed"))) {
            return "已停止生成";
        }
        return "网络异常：" + (msg != null ? msg : e.getClass().getSimpleName());
    }

    private static String extractServerMessage(String rawBody) {
        if (rawBody == null || rawBody.trim().isEmpty()) {
            return "";
        }
        try {
            JSONObject obj = new JSONObject(rawBody.trim());
            if (obj.has("error")) {
                Object err = obj.get("error");
                if (err instanceof JSONObject) {
                    return ((JSONObject) err).optString("message", "");
                }
                return String.valueOf(err);
            }
        } catch (Exception ignored) {
        }
        return "";
    }
}
