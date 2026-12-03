package com.taxprep.api.service;

import com.taxprep.api.dto.response.InboxItem;
import com.taxprep.api.dto.response.MessageResponse;

import java.util.List;

public interface MessageService {

    /** Staff side: the thread, and the client's messages are marked read. */
    List<MessageResponse> staffThread(Long engagementId);
    MessageResponse staffSend(Long engagementId, String body, String staffEmail);
    List<InboxItem> inbox();

    /** Portal side: callers have already checked that the engagement belongs to the client. */
    List<MessageResponse> clientThread(Long engagementId);
    MessageResponse clientSend(Long engagementId, String body, String loginEmail, String clientName);
    long unreadForClient(Long engagementId);
}
