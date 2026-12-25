package com.t4kash.api.finance.controller;

import com.t4kash.api.config.ClientIpResolver;
import com.t4kash.api.finance.dto.AdminWithdrawalResponse;
import com.t4kash.api.finance.dto.PayWithdrawalRequest;
import com.t4kash.api.finance.dto.RejectWithdrawalRequest;
import com.t4kash.api.finance.service.WithdrawalAdminService;
import com.t4kash.api.identity.dto.AuthenticatedUserResponse;
import com.t4kash.api.identity.web.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/withdrawals")
@Tag(name = "Administracion", description = "Moderacion y seguimiento operativo")
@SecurityRequirement(name = "bearerAuth")
public class WithdrawalAdminController {
    private final WithdrawalAdminService withdrawalService;
    private final ClientIpResolver clientIpResolver;

    public WithdrawalAdminController(WithdrawalAdminService withdrawalService, ClientIpResolver clientIpResolver) {
        this.withdrawalService = withdrawalService;
        this.clientIpResolver = clientIpResolver;
    }

    @GetMapping
    @Operation(summary = "Listar retiros por estado")
    public List<AdminWithdrawalResponse> list(
            @CurrentUser(role = "ADMIN") AuthenticatedUserResponse admin,
            @RequestParam(defaultValue = "PENDIENTE") String estado,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return withdrawalService.list(estado, page, size);
    }

    @PostMapping("/{withdrawalId}/take")
    @Operation(summary = "Tomar un retiro para transferirlo")
    public AdminWithdrawalResponse take(
            @CurrentUser(role = "ADMIN") AuthenticatedUserResponse admin,
            @PathVariable Integer withdrawalId,
            HttpServletRequest servletRequest
    ) {
        return withdrawalService.take(
                admin.idUsuario(), withdrawalId, clientIp(servletRequest), userAgent(servletRequest)
        );
    }

    @PostMapping("/{withdrawalId}/pay")
    @Operation(summary = "Marcar como pagado un retiro ya transferido")
    public AdminWithdrawalResponse pay(
            @CurrentUser(role = "ADMIN") AuthenticatedUserResponse admin,
            @PathVariable Integer withdrawalId,
            @Valid @RequestBody PayWithdrawalRequest request,
            HttpServletRequest servletRequest
    ) {
        return withdrawalService.pay(
                admin.idUsuario(), withdrawalId, request.referencia(),
                clientIp(servletRequest), userAgent(servletRequest)
        );
    }

    @PostMapping("/{withdrawalId}/reject")
    @Operation(summary = "Rechazar un retiro y devolver el monto al saldo")
    public AdminWithdrawalResponse reject(
            @CurrentUser(role = "ADMIN") AuthenticatedUserResponse admin,
            @PathVariable Integer withdrawalId,
            @Valid @RequestBody RejectWithdrawalRequest request,
            HttpServletRequest servletRequest
    ) {
        return withdrawalService.reject(
                admin.idUsuario(), withdrawalId, request.motivo(),
                clientIp(servletRequest), userAgent(servletRequest)
        );
    }

    private String clientIp(HttpServletRequest request) {
        return clientIpResolver.resolve(request);
    }

    private String userAgent(HttpServletRequest request) {
        return request.getHeader(HttpHeaders.USER_AGENT);
    }
}
