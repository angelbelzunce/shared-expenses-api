package com.angelbelzunce.ingresos_y_gastos.service.impl;

import com.angelbelzunce.ingresos_y_gastos.entity.RefreshToken;
import com.angelbelzunce.ingresos_y_gastos.entity.User;
import com.angelbelzunce.ingresos_y_gastos.exception.InvalidRefreshTokenException;
import com.angelbelzunce.ingresos_y_gastos.repository.RefreshTokenRepository;
import com.angelbelzunce.ingresos_y_gastos.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class RefreshTokenServiceImpl implements RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${jwt.refresh-expiration-days}")
    private Long expiration;

    @Override
    public String create(User user) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        RefreshToken refreshToken = new RefreshToken(
                null,
                user,
                hash(rawToken),
                LocalDateTime.now().plusDays(expiration));

        refreshTokenRepository.save(refreshToken);

        return rawToken;
    }

    @Transactional
    @Override
    public void deleteAllByUser(Long userId) {

        refreshTokenRepository.deleteByUserId(userId);
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    @Override
    public User consume(String rawToken) {
        RefreshToken refreshToken = refreshTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new InvalidRefreshTokenException("Invalid token"));

        refreshTokenRepository.delete(refreshToken);

        if (refreshToken.getExpiresAt().isBefore(LocalDateTime.now())){
            throw new InvalidRefreshTokenException("Invalid token");
        }

        return refreshToken.getUser();

    }

    @Transactional
    @Override
    public void revoke(String rawToken) {

        refreshTokenRepository.findByTokenHash(hash(rawToken)).ifPresent(refreshTokenRepository::delete);

    }

    private String hash(String rawToken){
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not avaiable", e);
        }
    }



}
