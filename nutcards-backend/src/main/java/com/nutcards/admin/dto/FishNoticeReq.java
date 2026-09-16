package com.nutcards.admin.dto;

import lombok.Data;

/** 鱼讯推送请求 */
@Data
public class FishNoticeReq {
    private String title;   // 标题
    private String content; // 正文（长文本，可含 emoji/换行）
}
