package com.collecta.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateProfileRequest(
    @NotNull UUID userId,
    @NotBlank @Email String email,
    @NotBlank @Size(min = 3, max = 50) String username
) {}