package br.com.tcc.service.agente;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

@Component
public class AcessoAgente {
    public static final String COOKIE = "mindai_acesso";
    private final SecureRandom aleatorio = new SecureRandom();

    public String proprietario(HttpServletRequest requisicao, HttpServletResponse resposta) {
        if (requisicao.getAttribute("mindai.dono") instanceof String dono) return dono;
        String token = null;
        if (requisicao.getCookies() != null) {
            for (Cookie cookie : requisicao.getCookies()) {
                if (COOKIE.equals(cookie.getName()) && cookie.getValue().matches("[A-Za-z0-9_-]{43}")) {
                    token = cookie.getValue();
                    break;
                }
            }
        }
        if (token == null) {
            byte[] segredo = new byte[32];
            aleatorio.nextBytes(segredo);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(segredo);
        }
        resposta.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, token)
                .path("/").httpOnly(true).secure(requisicao.isSecure()).sameSite("Lax")
                .maxAge(Duration.ofDays(365)).build().toString());
        resposta.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        try {
            String dono = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
            requisicao.setAttribute("mindai.dono", dono);
            return dono;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível.", e);
        }
    }

    public void validarRequisicao(HttpServletRequest requisicao) {
        if (!"true".equals(requisicao.getHeader("X-MindAI-Request")) || CorsUtils.isCorsRequest(requisicao)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Abra o sistema e tente novamente.");
        }
    }
}
