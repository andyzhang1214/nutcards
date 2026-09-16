package com.nutcards.admin.dto;

import lombok.Data;

/** 管理端修改密码请求 */
@Data
public class ChangePwdReq {
    private String oldPassword;      // 旧密码
    private String newPassword;      // 新密码（至少 6 位）
    private String confirmPassword;  // 确认新密码
}
