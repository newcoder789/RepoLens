package com.example.backend.dto;

import java.util.UUID;

/*
A Java record automatically provides:
- Constructor
- Getters (accessors)
- equals()
- hashCode()
- toString()
*/
public record UserResponse(
    UUID id, 
    Long githubid,
    String githubUsername,
    String displayName,
    String avatarUrl
) {
    
}
