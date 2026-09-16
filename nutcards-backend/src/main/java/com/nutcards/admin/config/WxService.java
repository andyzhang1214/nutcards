package com.nutcards.admin.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * 微信小程序服务端能力：code 换 openid、code 换手机号、access_token。
 * demo 模式（未配置真实 appid）下，直接用 code 当 openid，方便本地联调。
 */
@Service
public class WxService {

    @Value("${wx.appid:wx_demo_appid}")
    private String appid;

    @Value("${wx.secret:demo_secret}")
    private String secret;

    @Value("${wx.demo:true}")
    private boolean demo;

    private final RestTemplate rest = new RestTemplate();

    private String cachedToken;
    private long tokenExpireAt = 0;

    public String code2Openid(String code) {
        if (demo || "wx_demo_appid".equals(appid)) {
            // 演示：code 直接作为 openid，无需真实小程序
            return code;
        }
        String url = "https://api.weixin.qq.com/sns/jscode2session"
                + "?appid=" + appid + "&secret=" + secret
                + "&js_code=" + code + "&grant_type=authorization_code";
        try {
            WxSession resp = rest.getForObject(url, WxSession.class);
            if (resp != null && resp.openid != null) return resp.openid;
        } catch (Exception e) {
            // 失败时回退为 code，保证联调不中断
        }
        return code;
    }

    /** 获取全局 access_token（缓存到过期前 60 秒）；demo 模式不可用 */
    public String getAccessToken() {
        if (demo || "wx_demo_appid".equals(appid)) {
            throw new IllegalArgumentException("演示模式不支持获取 access_token");
        }
        if (cachedToken != null && System.currentTimeMillis() < tokenExpireAt) {
            return cachedToken;
        }
        String url = "https://api.weixin.qq.com/cgi-bin/token"
                + "?grant_type=client_credential&appid=" + appid + "&secret=" + secret;
        WxToken resp = rest.getForObject(url, WxToken.class);
        if (resp == null || resp.access_token == null || resp.access_token.isBlank()) {
            throw new IllegalArgumentException("获取微信 access_token 失败: "
                    + (resp != null ? resp.errmsg : "无响应"));
        }
        cachedToken = resp.access_token;
        tokenExpireAt = System.currentTimeMillis() + (resp.expires_in - 60L) * 1000L;
        return cachedToken;
    }

    /** 用 getPhoneNumber 的 code 换取真实手机号；demo 模式不可用 */
    public String getPhoneByCode(String code) {
        if (demo || "wx_demo_appid".equals(appid)) {
            throw new IllegalArgumentException("演示模式请通过 demo 方式绑定手机号");
        }
        String url = "https://api.weixin.qq.com/wxbusiness/getphonenumber?access_token=" + getAccessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> entity = new HttpEntity<>(Map.of("code", code), headers);
        WxPhone resp = rest.postForObject(url, entity, WxPhone.class);
        if (resp == null || resp.phone_info == null || resp.phone_info.phoneNumber == null
                || resp.phone_info.phoneNumber.isBlank()) {
            throw new IllegalArgumentException("获取手机号失败: " + (resp != null ? resp.errmsg : "无响应"));
        }
        return resp.phone_info.phoneNumber;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class WxSession {
        public String openid;
        public String session_key;
        public String unionid;
        public String errcode;
        public String errmsg;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class WxToken {
        public String access_token;
        public int expires_in;
        public String errmsg;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private static class WxPhone {
        public int errcode;
        public String errmsg;
        public PhoneInfo phone_info;

        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class PhoneInfo {
            public String phoneNumber;
        }
    }
}
