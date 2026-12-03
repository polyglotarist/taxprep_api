package com.taxprep.api.service.impl;

import com.taxprep.api.dto.response.InboxItem;
import com.taxprep.api.dto.response.MessageResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.Message;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.MessageRepository;
import com.taxprep.api.service.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MessageServiceImpl implements MessageService {

    private final MessageRepository messageRepository;
    private final EngagementRepository engagementRepository;
    private final AppUserRepository userRepository;
    private final Clock clock;

    @Override
    public List<MessageResponse> staffThread(Long engagementId) {
        find(engagementId);
        messageRepository.markRead(engagementId, true, clock.instant());
        return messageRepository.findByEngagementIdOrderBySentAtAscIdAsc(engagementId).stream()
            .map(m -> toResponse(m, true)).toList();
    }

    @Override
    public MessageResponse staffSend(Long engagementId, String body, String staffEmail) {
        Engagement engagement = find(engagementId);
        String name = userRepository.findByEmail(staffEmail).map(AppUser::displayName).orElse("TaxPrep");
        // Replying means the client's messages have been seen
        messageRepository.markRead(engagementId, true, clock.instant());
        return toResponse(save(engagement, false, staffEmail, name, body), true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InboxItem> inbox() {
        List<Object[]> rows = messageRepository.unreadFromClients();
        Map<Long, Engagement> engagements = engagementRepository.findAllById(rows.stream().map(r -> (Long) r[0]).toList())
            .stream().collect(Collectors.toMap(Engagement::getId, Function.identity()));
        return rows.stream().map(r -> {
            Engagement e = engagements.get((Long) r[0]);
            return new InboxItem(e.getId(), e.getClient().displayName(), e.getService().getCode(), e.getTaxYear(),
                e.getPreparer() == null ? null : e.getPreparer().displayName(),
                ((Number) r[1]).longValue(), (java.time.Instant) r[2]);
        }).toList();
    }

    @Override
    public List<MessageResponse> clientThread(Long engagementId) {
        messageRepository.markRead(engagementId, false, clock.instant());
        return messageRepository.findByEngagementIdOrderBySentAtAscIdAsc(engagementId).stream()
            .map(m -> toResponse(m, false)).toList();
    }

    @Override
    public MessageResponse clientSend(Long engagementId, String body, String loginEmail, String clientName) {
        Engagement engagement = find(engagementId);
        messageRepository.markRead(engagementId, false, clock.instant());
        return toResponse(save(engagement, true, loginEmail, clientName, body), false);
    }

    @Override
    @Transactional(readOnly = true)
    public long unreadForClient(Long engagementId) {
        return messageRepository.countByEngagementIdAndFromClientAndReadAtIsNull(engagementId, false);
    }

    private Message save(Engagement engagement, boolean fromClient, String email, String name, String body) {
        if (engagement.getClient().isAnonymised()) {
            throw new BusinessRuleException("The client of engagement " + engagement.getId() + " is anonymised");
        }
        Message m = new Message();
        m.setEngagement(engagement);
        m.setFromClient(fromClient);
        m.setSenderEmail(email);
        m.setSenderName(name);
        m.setBody(body.strip());
        m.setSentAt(clock.instant());
        Message saved = messageRepository.save(m);
        log.info("Engagement {} message {} from {}", engagement.getId(), saved.getId(), fromClient ? "client" : "staff");
        return saved;
    }

    /** Staff see who wrote; clients see the staff member's name but not their email. */
    private static MessageResponse toResponse(Message m, boolean forStaff) {
        String email = forStaff || m.isFromClient() ? m.getSenderEmail() : null;
        return new MessageResponse(m.getId(), m.getEngagement().getId(), m.isFromClient(), m.getSenderName(), email,
            m.getBody(), m.getSentAt(), m.getReadAt());
    }

    private Engagement find(Long id) {
        return engagementRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Engagement", id));
    }
}
