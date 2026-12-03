package com.taxprep.api.controller;

import com.taxprep.api.dto.request.MessageRequest;
import com.taxprep.api.dto.response.InboxItem;
import com.taxprep.api.dto.response.MessageResponse;
import com.taxprep.api.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Messages", description = "Conversation with the client about one engagement")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER','REVIEWER')")
public class MessageController {

    private final MessageService messageService;

    @GetMapping("/messages/inbox")
    @Operation(summary = "Threads with unread messages from clients, newest first")
    public List<InboxItem> inbox() {
        return messageService.inbox();
    }

    @GetMapping("/engagements/{id}/messages")
    @Operation(summary = "The thread, oldest first; the client's messages are marked read")
    public List<MessageResponse> thread(@PathVariable Long id) {
        return messageService.staffThread(id);
    }

    @PostMapping("/engagements/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK','PREPARER')")
    @Operation(summary = "Write to the client")
    public MessageResponse send(@PathVariable Long id, @Valid @RequestBody MessageRequest request,
                                @Parameter(hidden = true) Authentication auth) {
        return messageService.staffSend(id, request.body(), auth.getName());
    }
}
