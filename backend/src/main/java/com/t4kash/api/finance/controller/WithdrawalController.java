package com.t4kash.api.finance.controller;

import com.t4kash.api.config.ClientIpResolver;
import com.t4kash.api.finance.dto.CreateWithdrawalRequest;
import com.t4kash.api.finance.dto.PayoutAccountResponse;
import com.t4kash.api.finance.dto.SavePayoutAccountRequest;
import com.t4kash.api.finance.dto.WithdrawalResponse;
import com.t4kash.api.finance.service.PayoutAccountService;
import com.t4kash.api.finance.service.WithdrawalService;
import com.t4kash.api.identity.dto.AuthenticatedUserResponse;
import com.t4kash.api.identity.web.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/wallet")
@Tag(name = "Retiros", description = "Cuenta para recibir y retiros del saldo propio")
@SecurityRequirement(name = "bearerAuth")
public class WithdrawalController {
    private final PayoutAccountService accountService;
    private final WithdrawalService withdrawalService;
    private final ClientIpResolver clientIpResolver;

    public WithdrawalController(
            PayoutAccountService accountService,
            WithdrawalService withdrawalService,
            ClientIpResolver clientIpResolver
    ) {
        this.accountService = accountService;
        this.withdrawalService = withdrawalService;
        this.clientIpResolver = clientIpResolver;
    }

    @GetMapping("/payout-account")
    @Operation(summary = "Consultar mi cuenta para recibir retiros")
    public ResponseEntity<PayoutAccountResponse> getAccount(@CurrentUser AuthenticatedUserResponse user) {
        return accountService.find(user.idUsuario())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/payout-account")
    @Operation(summary = "Guardar o cambiar mi cuenta para recibir retiros")
    public PayoutAccountResponse saveAccount(
            @CurrentUser AuthenticatedUserResponse user,
            @Valid @RequestBody SavePayoutAccountRequest request,
            HttpServletRequest servletRequest
    ) {
        return accountService.save(user.idUsuario(), request, clientIp(servletRequest), userAgent(servletRequest));
    }

    @DeleteMapping("/payout-account")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar mi cuenta para recibir retiros")
    public void deleteAccount(@CurrentUser AuthenticatedUserResponse user, HttpServletRequest servletRequest) {
        accountService.delete(user.idUsuario(), clientIp(servletRequest), userAgent(servletRequest));
    }

    @GetMapping("/withdrawals")
    @Operation(summary = "Listar mis retiros")
    public List<WithdrawalResponse> list(
            @CurrentUser AuthenticatedUserResponse user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return withdrawalService.list(user.idUsuario(), page, size);
    }

    @PostMapping("/withdrawals")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Pedir un retiro de mi saldo")
    public WithdrawalResponse request(
            @CurrentUser AuthenticatedUserResponse user,
            @Valid @RequestBody CreateWithdrawalRequest request,
            HttpServletRequest servletRequest
    ) {
        return withdrawalService.request(
                user.idUsuario(), request.monto(), clientIp(servletRequest), userAgent(servletRequest)
        );
    }

    @PostMapping("/withdrawals/{withdrawalId}/cancel")
    @Operation(summary = "Cancelar un retiro que nadie empezo a pagar")
    public WithdrawalResponse cancel(
            @CurrentUser AuthenticatedUserResponse user,
            @PathVariable Integer withdrawalId,
            HttpServletRequest servletRequest
    ) {
        return withdrawalService.cancel(
                user.idUsuario(), withdrawalId, clientIp(servletRequest), userAgent(servletRequest)
        );
    }

    private String clientIp(HttpServletRequest request) {
        return clientIpResolver.resolve(request);
    }

    private String userAgent(HttpServletRequest request) {
        return request.getHeader(HttpHeaders.USER_AGENT);
    }
}
