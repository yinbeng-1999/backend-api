package com.example.backend_api.greeting.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend_api.greeting.dto.GreetingRequest;
import com.example.backend_api.greeting.dto.GreetingResponse;

import jakarta.validation.Valid;

@RestController
public class GreetingController {

    @GetMapping("/api/greetings")
    public List<GreetingResponse> greetings() {
        return List.of(
            new GreetingResponse("你好"),
            new GreetingResponse("歡迎學習後端")
        );
    }

    @GetMapping("/api/greetings/{name}")
    public GreetingResponse greetingByName(@PathVariable String name) {
        return new GreetingResponse("你好，" + name + "！");
    }

    @PostMapping("/api/greetings")
    public GreetingResponse createGreeting(@Valid @RequestBody GreetingRequest request) {
        return new GreetingResponse("你好，" + request.name() + "！");
    }
}
