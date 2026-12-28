package com.polyo.polyo.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfileRequest(
        @NotBlank @Size(min = 2, max = 20) String nickname,
        @NotBlank @Size(max = 50) String avatarBlockId,
        @NotBlank @Size(max = 30) String avatarBlockColor,
        @NotBlank @Size(max = 30) String avatarBackgroundColor) {
}
