package com.t4kash.api.moderation.controller;

import com.t4kash.api.identity.dto.AuthenticatedUserResponse;
import com.t4kash.api.identity.dto.PublicIdentityResponse;
import com.t4kash.api.identity.web.CurrentUser;
import com.t4kash.api.moderation.dto.BlockUserRequest;
import com.t4kash.api.moderation.dto.CreateUserReportRequest;
import com.t4kash.api.moderation.dto.ReportResponse;
import com.t4kash.api.moderation.service.ReportService;
import com.t4kash.api.moderation.service.UserBlockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Personas", description = "Bloquear y reportar personas")
@SecurityRequirement(name = "bearerAuth")
public class UserModerationController {
    private final UserBlockService blockService;
    private final ReportService reportService;

    public UserModerationController(UserBlockService blockService, ReportService reportService) {
        this.blockService = blockService;
        this.reportService = reportService;
    }

    @PostMapping("/users/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Bloquear a una persona")
    public void block(
            @CurrentUser AuthenticatedUserResponse user,
            @PathVariable Integer userId,
            @Valid @RequestBody(required = false) BlockUserRequest request
    ) {
        blockService.block(user.idUsuario(), userId, request == null ? null : request.motivo());
    }

    @DeleteMapping("/users/{userId}/block")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Desbloquear a una persona")
    public void unblock(@CurrentUser AuthenticatedUserResponse user, @PathVariable Integer userId) {
        blockService.unblock(user.idUsuario(), userId);
    }

    @GetMapping("/blocks")
    @Operation(summary = "Listar a las personas que bloquee")
    public List<PublicIdentityResponse> listBlocked(@CurrentUser AuthenticatedUserResponse user) {
        return blockService.listBlocked(user.idUsuario());
    }

    @PostMapping("/users/{userId}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reportar a una persona")
    public ReportResponse report(
            @CurrentUser AuthenticatedUserResponse user,
            @PathVariable Integer userId,
            @Valid @RequestBody CreateUserReportRequest request
    ) {
        return reportService.createUserReport(user.idUsuario(), userId, request);
    }
}
