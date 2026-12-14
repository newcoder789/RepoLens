package com.example.backend.entity;

import java.util.UUID;

import jakarta.persistence.Entity;

@Entity
public class User {
    private UUID id;
    private Long githubid;
    private String githubUsername;
    private String displayName;
    private String avatarUrl;
    private String accessToken;
    private String tokenScopes;

    
}
