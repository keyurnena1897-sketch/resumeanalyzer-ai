package com.prepline.dto; import java.util.List; public record QuizGenerationResponse(String quizId,String provider,List<QuizQuestionResponse> questions){}
