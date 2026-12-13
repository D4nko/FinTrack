package pl.engineering.dto;

public record TokenDto(String accessToken, String tokenType, long expiresIn) {}
