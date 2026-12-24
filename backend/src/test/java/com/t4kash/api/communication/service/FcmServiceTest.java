package com.t4kash.api.communication.service;

import com.google.firebase.messaging.MessagingErrorCode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FcmServiceTest {
    @ParameterizedTest
    @CsvSource({
            "UNREGISTERED,Requested entity was not found.,true",
            "SENDER_ID_MISMATCH,SenderId mismatch,true",
            "INVALID_ARGUMENT,The registration token is not a valid FCM registration token,true",
            "INVALID_ARGUMENT,Message is too big,false",
            "UNAVAILABLE,The service is currently unavailable.,false",
            ",Read timed out,false"
    })
    void onlyForgetsTokensThatFirebaseNamesAsDead(MessagingErrorCode code, String detail, boolean dead) {
        assertEquals(dead, FcmService.isDeadToken(code, detail));
    }
}
