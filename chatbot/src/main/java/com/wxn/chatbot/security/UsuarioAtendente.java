package com.wxn.chatbot.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import com.wxn.chatbot.model.Atendente;

final class UsuarioAtendente extends User {
    private static final long serialVersionUID = 1L;

    private final Long atendenteId;
    private final String versaoCredencial;

    UsuarioAtendente(Atendente atendente, CredencialAtendente credencial) {
        super(atendente.getEmail(), credencial.getSenhaHash(), atendente.isAtivo(), true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" + atendente.getPerfil().name())));
        atendenteId = atendente.getId();
        versaoCredencial = versao(credencial);
    }

    boolean correspondeA(Long id, CredencialAtendente credencial) {
        return Objects.equals(atendenteId, id) && credencial != null && versaoCredencial.equals(versao(credencial));
    }

    private static String versao(CredencialAtendente credencial) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(credencial.getSenhaHash().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível.", e);
        }
    }
}
