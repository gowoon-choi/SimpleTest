package com.gowoon.simpletest.feature.detail.util

fun tenth(value: Int): String = (value / 10.0).toString()

fun typeNameKo(apiName: String): String = when (apiName) {
    "normal" -> "노말"
    "fire" -> "불꽃"
    "water" -> "물"
    "electric" -> "전기"
    "grass" -> "풀"
    "ice" -> "얼음"
    "fighting" -> "격투"
    "poison" -> "독"
    "ground" -> "땅"
    "flying" -> "비행"
    "psychic" -> "에스퍼"
    "bug" -> "벌레"
    "rock" -> "바위"
    "ghost" -> "고스트"
    "dragon" -> "드래곤"
    "dark" -> "악"
    "steel" -> "강철"
    "fairy" -> "페어리"
    else -> apiName
}

fun statLabelKo(apiName: String): String = when (apiName) {
    "hp" -> "HP"
    "attack" -> "공격"
    "defense" -> "방어"
    "special-attack" -> "특공"
    "special-defense" -> "특방"
    "speed" -> "스피드"
    else -> apiName
}
