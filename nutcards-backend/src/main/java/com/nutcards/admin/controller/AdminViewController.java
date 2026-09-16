package com.nutcards.admin.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminViewController {

    /** 轻量后台管理页（前端登录后调用各 API） */
    @GetMapping({"/", "/admin"})
    public String index() {
        return "admin";
    }
}
