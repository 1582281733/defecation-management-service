package com.shulv.auth;

import com.shulv.common.ApiException;
import com.shulv.common.AppTimes;
import com.shulv.preference.PreferenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PreferenceService preferenceService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, PreferenceService preferenceService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.preferenceService = preferenceService;
    }

    @Transactional
    public AuthResponse register(AuthRequest request) {
        String username = request.username.trim();
        if (userRepository.existsByUsername(username)) {
            throw new ApiException(409, "这个用户名已经注册过了");
        }
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password));
        user.setCreatedAt(AppTimes.now());
        userRepository.saveAndFlush(user);
        preferenceService.createDefault(user.getId());
        return tokenOf(user);
    }

    public AuthResponse login(AuthRequest request) {
        String username = request.username.trim();
        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null || !passwordEncoder.matches(request.password, user.getPasswordHash())) {
            log.warn("用户登录失败 username={}", username);
            throw new ApiException(401, "用户名或密码不正确");
        }
        log.info("用户登录成功 username={} userId={}", username, user.getId());
        return tokenOf(user);
    }

    public AuthResponse me(long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ApiException(401, "请先登录"));
        return AuthResponse.of(null, user.getUsername());
    }

    private AuthResponse tokenOf(User user) {
        return AuthResponse.of(jwtService.create(user.getId(), user.getUsername()), user.getUsername());
    }
}
