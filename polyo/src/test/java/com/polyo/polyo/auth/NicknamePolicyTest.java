package com.polyo.polyo.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NicknamePolicyTest {
    @ParameterizedTest
    @ValueSource(strings = {
            "시발", "씨발놈아", "나는병신", "개새끼", "보지", "섹스왕",
            "시1발", "시x발", "시시발발", "다시발시발",
            "FUCK", "xXfuckXx", "fuuuck", "f1u2c3k", "sh1t", "s3x", "n1gger", "ssibal", "tlqkf",
            "이새끼야", "씨벌탱", "또라이", "느금마", "짱깨", "장애인", "일베충", "변태", "자살각", "몰카범",
            "운영자", "Admin", "retard", "phuck", "qhwl"})
    void rejectsInappropriateNicknames(String nickname) {
        assertThat(NicknamePolicy.check(nickname)).map(NicknamePolicy.Violation::code)
                .contains("INAPPROPRIATE_NICKNAME");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "폴리오", "블록친구", "Player1", "시바견", "시발점", "다시발로", "바보지만", "보지마세요", "과자지갑", "혼자지롱",
            "생존나무", "새끼고양이", "곱씹다", "자위대", "peacock", "Cocktail7", "Essex", "hajimemashite", "class5",
            "전염병", "닭볶음탕", "참새끼리", "슈발리에", "팔등신", "또라이언", "메갈로돈", "갈보리", "건강간식",
            "페도라", "최근친구", "혼자살래", "김치찌개", "피에로", "하나치킨", "아카펠라", "김정은", "삼시세끼",
            "badminton", "therapist", "heroine", "ashita", "hitchcock", "hangook", "Fukuoka",
            "restful", "smartwatch", "saltwater", "winegrower", "Yamashita", "Yoshitaka", "Dickinson", "octopussy"})
    void acceptsOrdinaryNicknames(String nickname) {
        assertThat(NicknamePolicy.check(nickname)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a", "시 발", "시.발", "ㅅㅂ", "닉네임!", "abcdefghijklmnopqrstu"})
    void rejectsInvalidFormat(String nickname) {
        assertThat(NicknamePolicy.check(nickname)).map(NicknamePolicy.Violation::code)
                .contains("INVALID_NICKNAME");
    }
}
