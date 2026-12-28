package com.point.api.chat.web;

import com.point.api.chat.service.ChatService;
import com.point.api.chat.web.dto.ChatMessagePageResponse;
import com.point.api.chat.web.dto.ChatMessageResponse;
import com.point.api.chat.web.dto.SendChatMessageRequest;
import com.point.api.common.security.AuthenticatedUser;
import com.point.api.establishment.web.dto.OperatingStatusResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/establishments/{establishmentId}/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping("/status")
    public OperatingStatusResponse status(@PathVariable UUID establishmentId) {
        return chatService.getStatus(establishmentId);
    }

    @GetMapping("/messages")
    public ChatMessagePageResponse messages(
            @PathVariable UUID establishmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) Integer size) {
        return chatService.listMessages(establishmentId, date, cursor, size);
    }

    @PostMapping("/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatMessageResponse send(@PathVariable UUID establishmentId,
                                    @AuthenticationPrincipal Jwt jwt,
                                    @Valid @RequestBody SendChatMessageRequest request) {
        return chatService.sendMessage(establishmentId, AuthenticatedUser.id(jwt), request.content());
    }
}
