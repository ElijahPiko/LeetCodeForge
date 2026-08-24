package com.skillforge.controller;

import com.skillforge.config.AppConfig;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.*;

@Controller
public class PageController {

    @GetMapping("/")
    public String index(Model model) {
        // 传递 List<String>，让 Thymeleaf JavaScript inlining 自动序列化为 JS 数组
        model.addAttribute("topics", Arrays.asList(AppConfig.TOPIC_NAMES));
        return "index";
    }
}
