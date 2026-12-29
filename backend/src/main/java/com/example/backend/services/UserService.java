package com.example.backend.services;

import java.util.Map;
import java.util.UUID;

import org.springframework.security.crypto.encrypt.TextEncryptor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.entity.User;
import com.example.backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;
 
@Service
@RequiredArgsConstructor
public class UserService {
    public final UserRepository userRepository;
    public final TextEncryptor tokenEncryptor;
    
    @Transactional
    public User upsertFromGithub(Map<String, Object> attributes, String accessToken, String tokenScope) {
        Long githubid = toLong(attributes.get("id"));
        String login = (String) attributes.get("login");
        String name = (String) attributes.get("name");
        String avatarUrl = (String) attributes.get("avatar_url");
        String displayName = (name != null && !name.isBlank()) ? name : login;

        User user = userRepository.findByGithubid(githubid)
                .map(existingUser -> {
                    existingUser.setGithubUsername(login);
                    existingUser.setDisplayName(displayName);
                    existingUser.setAvatarUrl(avatarUrl);
                    existingUser.setAccessToken(tokenEncryptor.encrypt(accessToken));
                    existingUser.setTokenScopes(tokenScope);
                    return existingUser;
                })
                .orElseGet(() -> User.builder()
                        .githubid(githubid)
                        .githubUsername(login)
                        .displayName(displayName)
                        .avatarUrl(avatarUrl)
                        .accessToken(tokenEncryptor.encrypt(accessToken))
                        .tokenScopes(tokenScope)
                        .build());
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User requiredById(UUID id){
        return userRepository.findById(id).orElseThrow(()->  new IllegalArgumentException("User not Found"));
    }

    public String decryptAccessToken(User user){
        return tokenEncryptor.decrypt(user.getAccessToken());
    }

    private static Long toLong(Object value){
        if(value instanceof Number number){
            return number.longValue();
        }
        return Long.parseLong(String.valueOf(value));
    }

}
