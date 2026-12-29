package com.polyo.polyo.auth;

import com.polyo.polyo.score.UserGameScore;
import com.polyo.polyo.score.UserGameScoreRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final UserGameScoreRepository scoreRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public AuthService(UserRepository userRepository, UserGameScoreRepository scoreRepository,
                       PasswordEncoder passwordEncoder, JwtTokenProvider tokenProvider) {
        this.userRepository = userRepository;
        this.scoreRepository = scoreRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
    }

    @Transactional
    public SignupResponse signup(SignupRequest request) {
        validatePassword(request.password());
        validateNickname(request.nickname());
        if (userRepository.existsByLoginId(request.loginId())) {
            throw new AuthException("DUPLICATE_LOGIN_ID", "이미 사용 중인 아이디입니다.", 409);
        }
        if (userRepository.existsByNickname(request.nickname())) {
            throw new AuthException("DUPLICATE_NICKNAME", "이미 사용 중인 닉네임입니다.", 409);
        }
        try {
            User user = userRepository.save(User.create(
                    request.loginId(), passwordEncoder.encode(request.password()), request.nickname()));
            scoreRepository.save(new UserGameScore(user.getId()));
            return new SignupResponse(String.valueOf(user.getId()), user.getLoginId(), user.getNickname());
        } catch (DataIntegrityViolationException exception) {
            throw new AuthException("DUPLICATE_USER_INFO", "이미 사용 중인 아이디 또는 닉네임입니다.", 409);
        }
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByLoginId(request.loginId()).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new AuthException("INVALID_CREDENTIALS", "아이디 또는 비밀번호가 일치하지 않습니다.", 401);
        }
        return new LoginResponse(tokenProvider.create(user), "Bearer", tokenProvider.expiresInSeconds(),
                new UserResponse(String.valueOf(user.getId()), user.getLoginId(), user.getNickname()));
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(long userId) {
        return userRepository.findById(userId)
                .map(user -> new UserResponse(String.valueOf(user.getId()), user.getLoginId(), user.getNickname()))
                .orElseThrow(() -> new AuthException("UNAUTHENTICATED", "로그인이 필요합니다.", 401));
    }

    private void validatePassword(String password) {
        if (!password.matches("^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z\\d]).{8,64}$")) {
            throw new AuthException("INVALID_PASSWORD", "비밀번호 형식이 올바르지 않습니다.", 400);
        }
    }

    private void validateNickname(String nickname) {
        NicknamePolicy.check(nickname).ifPresent(violation -> {
            throw new AuthException(violation.code(), violation.message(), 400);
        });
    }
}
