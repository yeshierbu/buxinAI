package org.erbu.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
@RestController
public class IndexController {

    @GetMapping("/")
    public String index() {
        return "✅ SpringAI 项目启动成功！";
    }
}