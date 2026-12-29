package com.polyo.polyo.auth;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** 회원가입과 프로필 수정이 함께 쓰는 닉네임 규칙. */
public final class NicknamePolicy {
    private static final Pattern FORMAT = Pattern.compile("^[가-힣A-Za-z0-9]{2,20}$");

    private static final Pattern KOREAN_BLOCKED = anyOf(List.of(
            // 욕설
            "시발", "씨발", "시팔", "씨팔", "시빨", "씨빨", "쉬발", "쉬팔", "슈발", "쓰발", "싀발", "씌발", "시이발", "씨이발", "시벌",
            "씨벌", "쉬벌", "쓰벌", "씨바", "시바놈", "시바년", "시부럴", "씨부럴", "씹", "썅", "쌍놈", "쌍년", "잡놈", "잡년", "년놈",
            "병신", "븅신", "빙신", "병쉰", "병딱", "븅딱", "등신", "지랄", "지럴", "쥐랄", "염병", "옘병", "좆", "좃", "좇", "좋까",
            "조까", "존나", "새끼", "쌔끼", "색끼", "쉐끼", "섀끼", "새키", "쌔키", "개색기", "개쉐이", "개자식", "개놈", "개년", "개쓰레기",
            "호로자식", "후레자식", "또라이", "똘아이", "미친놈", "미친년", "미친넘", "찐따", "닥쳐", "뒤져라", "뒤질래", "뒈져", "뒈질",
            // 패드립과 비하
            "느금", "느그엄", "느그애", "느개비", "니애미", "니에미", "니애비", "니에비", "니엄마", "지애미", "지에미", "지애비", "니미럴",
            "니미랄", "니미씨", "니미뽕", "애미없", "에미없", "애비없", "엠창", "앰창", "엄창", "엠생", "앰생", "한남충", "한녀충", "맘충",
            "급식충", "설명충", "똥꼬충", "김치녀", "김치남", "된장녀", "틀딱", "꼴페미", "페미나치", "일베", "메갈", "워마드", "장애인",
            "정신병자", "저능아", "짱깨", "짱개", "짱께", "쪽바리", "쪽발이", "조센징", "깜둥이", "니그로", "똥양인", "개독교", "홍어족", "홍어충",
            "홍어놈", "전라디언", "절라디언", "개쌍도", "노알라", "노운지", "응디시티", "문재앙", "쥐박이", "닭근혜", "윤썩열", "찢재명", "슨상님",
            "핵대중",
            // 성적 표현
            "보지", "봊", "보빨", "자지", "꼬추", "부랄", "붕알", "불알", "섹스", "쎅", "섹쓰", "섹수", "섹파", "야동", "야설", "야짤",
            "야애니", "야겜", "포르노", "자위", "딸딸이", "폭딸", "후장", "젖꼭지", "젖가슴", "젖탱", "찌찌", "슴가", "빨통", "정액", "애액",
            "질싸", "질내사정", "오르가즘", "오르가슴", "펠라치오", "사까시", "빠구리", "빠굴", "콘돔", "딜도", "변태", "음란물", "음란마",
            "음란한", "음탕한", "음탕녀", "창녀", "창년", "창놈", "갈보", "화냥년", "육변기", "걸레년", "매춘", "윤락", "성매매", "조건만남",
            "원조교제",
            // 범죄와 혐오
            "강간", "윤간", "성폭행", "성추행", "성희롱", "성범죄", "성노예", "몰카", "근친", "페도", "로리콘", "쇼타콘", "소아성애", "자살",
            "살인마", "살인자", "테러리스트", "히틀러", "네오나치", "나치당", "홀로코스트", "필로폰", "히로뽕", "대마초",
            // 운영자 사칭
            "운영자", "운영진", "운영팀", "관리자", "공식계정"));

    // 금칙어를 우연히 포함하는 정상 표현. 검사 전에 지운다.
    private static final Pattern KOREAN_ALLOWED = anyOf(List.of(
            "시발점", "시발역", "시발표", "시발행", "시발생", "시발전", "시발견", "시발달", "시발매", "다시발", "역시발", "잠시발", "즉시발",
            "도시발", "택시발", "접시발", "솜씨발", "날씨발", "다시벌", "역시벌", "시벌써", "시벌집", "슈발리에", "날씨바", "아저씨바", "아가씨바",
            "글씨바", "솜씨바", "마음씨바", "불씨바", "씹어", "씹는", "곱씹", "등신대", "등신불", "일등신", "이등신", "삼등신", "사등신", "오등신",
            "육등신", "칠등신", "팔등신", "구등신", "십등신", "초등신", "중등신", "고등신", "평등신", "전염병", "감염병", "좇아", "좇는", "좇다",
            "좇을", "좇고", "조까지", "조까치", "생존나", "공존나", "보존나", "의존나", "새끼고양이", "새끼냥", "새끼강아지", "새끼곰", "새끼호랑이",
            "새끼사자", "새끼여우", "새끼늑대", "새끼토끼", "새끼오리", "새끼돼지", "새끼펭귄", "새끼양", "새끼용", "새끼손", "새끼발", "새끼줄",
            "새끼리", "새키우", "새키워", "새키운", "새키보", "개년계", "개년도", "또라이언", "또라이벌", "또라이트", "또라이브", "또라이더",
            "또라이스", "들이닥쳐", "닥쳐온", "닥쳐올", "언니엄마", "머니엄마", "지애미소", "지애미모", "일베스", "일베이", "일베개", "일베란다",
            "일베풀", "메갈로", "오메갈", "짱개구리", "짱개발", "짱개미", "짱개그", "바보지", "보지마", "보지말", "보지않", "보지못", "보지도",
            "해보지", "가보지", "얕보지", "돌보지", "깔보지", "엿보지", "보빨리", "보빨래", "보빨간", "보빨강", "자지마", "자지말", "자지않",
            "자지못", "자지러", "혼자지", "과자지", "감자지", "피자지", "여자지", "남자지", "모자지", "의자지", "각자지", "사자지", "부자지",
            "자위대", "혼자위", "여자위", "남자위", "의자위", "모자위", "피자위", "과자위", "각자위", "사자위", "왕자위", "상자위", "탁자위",
            "부자위", "액자위", "이불알", "등불알", "촛불알", "불알아", "불알림", "야동네", "이야동", "야설레", "야설렁", "이야설", "대빙신",
            "오후장", "직후장", "전후장", "사후장", "이후장", "찌찌개", "모찌찌", "사슴가", "가슴가", "머슴가", "정액제", "정액권", "일정액",
            "특정액", "고정액", "예정액", "지정액", "측정액", "한정액", "인정액", "결정액", "설정액", "산정액", "갈보리", "갈보자", "건강간",
            "윤간호", "몰카페", "근친구", "근친해", "근친절", "카페도", "페도라", "혼자살", "과자살", "피자살", "감자살", "의자살", "모자살",
            "여자살", "남자살", "부자살", "사자살"));

    private static final Pattern ENGLISH_BLOCKED = anyOf(List.of(
            // 영어
            "fuck", "fck", "fuk", "phuck", "shit", "bitch", "biatch", "btch", "asshole",
            "arsehole", "dumbass", "goddamn", "douchebag", "bastard", "dick", "cock", "cunt", "pussy",
            "penis", "vagina", "clitoris", "scrotum", "testicle", "nipple", "dildo", "blowjob", "handjob",
            "cumshot", "creampie", "deepthroat", "gangbang", "bukkake", "jizz", "orgasm", "masturbat",
            "porn", "hentai", "sex", "milf", "onlyfans", "xvideos", "xhamster", "whore", "slut", "skank",
            "hooker", "prostitut", "wanker", "twat",
            // 혐오와 범죄
            "nigger", "nigga", "negro", "faggot", "retard", "tranny", "chink", "hitler", "nazi",
            "swastika", "holocaust", "terrorist", "binladen", "rapist", "molest", "incest", "pedophil",
            "pedobear", "lolicon", "shotacon", "suicide", "killyourself", "cocaine", "heroin",
            // 운영자 사칭
            "admin", "moderator",
            // 한국어 욕설의 로마자 표기
            "sibal", "shibal", "ssipal", "byeongsin", "byeongshin", "byungsin", "byungshin", "jiral",
            "saekki",
            // 한글을 영문 자판으로 친 것: 시발 시팔 병신 지랄 존나 개새끼 섹스 보지 자지 느금마 니애미 엠창 엄창 미친놈 미친년 창녀 강간 찐따 닥쳐
            "tlqkf", "tlvkf", "qudtls", "wlfkf", "whssk", "rotorl", "tprtm", "qhwl", "wkwl", "smrmaak",
            "sldoal", "dpackd", "djackd", "alclssha", "alclssus", "ckdsu", "rkdrks", "wlsek", "ekrcu"));

    private static final Pattern ENGLISH_ALLOWED = anyOf(List.of(
            "mashit", "ishita", "ashita", "aishit", "doushit", "watashit", "shitake", "shitsu", "shitzu",
            "dickens", "dickson", "riddick", "scunthorpe", "pussycat", "peacock", "cocktail", "hancock",
            "hitchcock", "cockpit", "cockatiel", "cockatoo", "cockroach", "cocker", "cockney", "woodcock",
            "shuttlecock", "essex", "sussex", "wessex", "middlesex", "sextant", "sextet", "therapist",
            "ashkenazi", "montenegro", "retardant", "milford", "heroine", "badmin", "fuku",
            "twatch", "twater", "witwat", "negrow", "stoneground", "negroni", "pachinko", "whittler",
            "trappist", "yoshit", "harshita", "shishito", "oshita", "eshita", "ushita", "ignazi",
            "benazir", "nazim", "dickinson", "dickerson", "benedick", "babcock", "cockatrice", "cockapoo",
            "cockade", "cockburn", "octopussy", "pussyfoot", "pussywillow", "broadmin", "padmin",
            "fukagawa", "fukaya"));

    private NicknamePolicy() {
    }

    public record Violation(String code, String message) {
    }

    public static Optional<Violation> check(String nickname) {
        if (!FORMAT.matcher(nickname).matches()) {
            return Optional.of(new Violation("INVALID_NICKNAME", "닉네임은 2~20자의 한글, 영문, 숫자만 사용할 수 있습니다."));
        }
        if (isInappropriate(nickname)) {
            return Optional.of(new Violation("INAPPROPRIATE_NICKNAME", "사용할 수 없는 단어가 포함된 닉네임입니다."));
        }
        return Optional.empty();
    }

    private static boolean isInappropriate(String nickname) {
        String lower = nickname.toLowerCase(Locale.ROOT);
        // "시1발", "시x발"처럼 사이에 끼운 글자와 "sh1t"처럼 숫자로 바꾼 글자도 잡는다.
        return contains(KOREAN_BLOCKED, KOREAN_ALLOWED, lower)
                || contains(KOREAN_BLOCKED, KOREAN_ALLOWED, lower.replaceAll("[^가-힣]", ""))
                || contains(ENGLISH_BLOCKED, ENGLISH_ALLOWED, lower)
                || contains(ENGLISH_BLOCKED, ENGLISH_ALLOWED, lower.replaceAll("[^a-z]", ""))
                || contains(ENGLISH_BLOCKED, ENGLISH_ALLOWED, digitsToLetters(lower));
    }

    private static boolean contains(Pattern blocked, Pattern allowed, String text) {
        // 공백으로 바꿔야 앞뒤 글자가 붙어 새 금칙어가 되지 않는다.
        return blocked.matcher(allowed.matcher(text).replaceAll(" ")).find();
    }

    private static String digitsToLetters(String text) {
        return text.replace('0', 'o').replace('1', 'i').replace('3', 'e')
                .replace('4', 'a').replace('5', 's').replace('7', 't');
    }

    /** 단어 중 하나와 일치하는 패턴. "fuuuck"처럼 글자를 반복해도 일치한다. */
    private static Pattern anyOf(List<String> words) {
        return Pattern.compile(words.stream()
                .map(word -> word.chars().mapToObj(letter -> (char) letter + "+").collect(Collectors.joining()))
                .collect(Collectors.joining("|")));
    }
}
