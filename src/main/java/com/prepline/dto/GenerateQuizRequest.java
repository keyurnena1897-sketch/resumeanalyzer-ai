package com.prepline.dto; import jakarta.validation.constraints.*; public record GenerateQuizRequest(@NotNull Long resumeId,@NotNull @Min(3) @Max(10) Integer questionCount){}
