package br.ufsc.mural.dto;

public record LoginResponse(String accessToken, long expiresIn) {
}
