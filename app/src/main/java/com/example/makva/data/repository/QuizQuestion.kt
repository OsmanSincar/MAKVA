package com.example.makva.data.repository

data class QuizQuestion(
    val cardId: Int,
    val topicId: Int,
    val topicTitle: String,
    val question: String,
    val options: List<String>,
    val correctAnswer: String
)