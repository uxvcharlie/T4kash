package com.t4kash.api.identity.controller;

import com.t4kash.api.config.ClientIpResolver;
import com.t4kash.api.identity.dto.AuthenticatedUserResponse;
import com.t4kash.api.identity.dto.DeleteAccountRequest;
import com.t4kash.api.identity.service.AccountDeletionService;
import com.t4kash.api.identity.web.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
@Tag(name = "Cuenta", description = "Administrar la cuenta propia")
@SecurityRequirement(name = "bearerAuth")
public class AccountController {
    private final AccountDeletionService deletionService;
    private final ClientIpResolver clientIpResolver;

    public AccountController(AccountDeletionService deletionService, ClientIpResolver clientIpResolver) {
        this.deletionService = deletionService;
        this.clientIpResolver = clientIpResolver;
    }

    @PostMapping("/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar mi cuenta y mis datos personales")
    public void delete(
            @CurrentUser AuthenticatedUserResponse user,
            @Valid @RequestBody DeleteAccountRequest request,
            HttpServletRequest servletRequest
    ) {
        deletionService.delete(
                user.idUsuario(),
                request.password(),
                clientIpResolver.resolve(servletRequest),
                servletRequest.getHeader(HttpHeaders.USER_AGENT)
        );
    }
}
