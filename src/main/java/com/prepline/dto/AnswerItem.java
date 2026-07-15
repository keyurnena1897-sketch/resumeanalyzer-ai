package com.prepline.dto; import jakarta.validation.constraints.*; public record AnswerItem(@NotNull Long questionId,@NotBlank String userAnswer){}
