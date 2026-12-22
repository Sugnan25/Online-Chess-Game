package com.chessarena.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {

    @GetMapping(value = {"/game/{code}", "/room/{code}"})
    public String forwardGameRoom() {
        return "forward:/index.html";
    }
}
