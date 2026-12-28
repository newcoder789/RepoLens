package com.example.backend.controllers;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.backend.dto.UserResponse;
import com.example.backend.entity.User;
import com.example.backend.security.AppUserPrincipal;
import com.example.backend.security.CurrentUser;

import lombok.AllArgsConstructor;

@RestController
@AllArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {
    private CurrentUser currentUser;

    @GetMapping("/login-url")
    public Map<String, String> loginUrl(){
        return Map.of("url", "/oauth2/authorization/github");
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(){
        AppUserPrincipal principal = currentUser.require();
        User user = principal.getUser();

        return ResponseEntity.ok(new UserResponse(
            user.getId(),
            user.getGithubid(),
            user.getGithubUsername(),
            user.getDisplayName(),
            user.getAvatarUrl()
        ));
    }




}
