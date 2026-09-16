package com.nutcards.admin.dto;

import lombok.Data;

/** 登录请求：小程序用 code；管理端用 username/password */
@Data
public class LoginReq {
    private String code;       // 小程序 wx.login 返回的 code
    private String username;   // 管理端账号
    private String password;   // 管理端密码

    // 小程序登录时，前端通过 wx.getUserProfile 获取的用户资料
    private String nickname;
    private String avatar;
}
