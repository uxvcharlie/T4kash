package com.t4kash.api.moderation.service;

import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.exception.ResourceNotFoundException;
import com.t4kash.api.identity.dto.PublicIdentityResponse;
import com.t4kash.api.identity.service.PublicProfileService;
import com.t4kash.api.marketplace.repository.UsuarioRepository;
import com.t4kash.api.moderation.entity.BloqueoUsuario;
import com.t4kash.api.moderation.repository.BloqueoUsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Bloqueos entre personas. Las consultas de la red ya los descartan en ambos sentidos; aqui se
 * administran y se consultan antes de acordar un trabajo nuevo.
 */
@Service
public class UserBlockService {
    private static final String ACTIVE_USER = "ACTIVO";

    private final BloqueoUsuarioRepository blockRepository;
    private final UsuarioRepository userRepository;
    private final PublicProfileService profileService;

    public UserBlockService(
            BloqueoUsuarioRepository blockRepository,
            UsuarioRepository userRepository,
            PublicProfileService profileService
    ) {
        this.blockRepository = blockRepository;
        this.userRepository = userRepository;
        this.profileService = profileService;
    }

    @Transactional
    public void block(Integer currentUserId, Integer userId, String reason) {
        if (currentUserId.equals(userId)) {
            throw new IllegalArgumentException("No podés bloquearte a vos mismo.");
        }
        userRepository.findById(userId)
                .filter(user -> ACTIVE_USER.equalsIgnoreCase(user.getEstadoUsuario()))
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos a esa persona."));
        blockRepository.block(
                currentUserId,
                userId,
                reason == null || reason.isBlank() ? null : reason.trim(),
                LocalDateTime.now()
        );
    }

    @Transactional
    public void unblock(Integer currentUserId, Integer userId) {
        blockRepository.unblock(currentUserId, userId);
    }

    @Transactional(readOnly = true)
    public List<PublicIdentityResponse> listBlocked(Integer currentUserId) {
        List<Integer> ids = blockRepository
                .findByIdUsuarioBloqueaOrderByFechaBloqueoDescIdBloqueoDesc(currentUserId)
                .stream()
                .map(BloqueoUsuario::getIdUsuarioBloqueado)
                .toList();
        Map<Integer, PublicIdentityResponse> identities = profileService.getIdentities(ids);
        return ids.stream().map(identities::get).filter(Objects::nonNull).toList();
    }

    @Transactional(readOnly = true)
    public boolean existsBetween(Integer oneUserId, Integer otherUserId) {
        return blockRepository.existsBetween(oneUserId, otherUserId);
    }

    /** No dice quien bloqueo a quien: eso es de la persona que lo hizo. */
    @Transactional(readOnly = true, noRollbackFor = ResourceConflictException.class)
    public void requireNoBlockBetween(Integer oneUserId, Integer otherUserId) {
        if (existsBetween(oneUserId, otherUserId)) {
            throw new ResourceConflictException("No podés acordar trabajos con esta persona.");
        }
    }
}
