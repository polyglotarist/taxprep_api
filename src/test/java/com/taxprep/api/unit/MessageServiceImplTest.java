package com.taxprep.api.unit;

import com.taxprep.api.dto.response.InboxItem;
import com.taxprep.api.dto.response.MessageResponse;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.entity.Client;
import com.taxprep.api.entity.Engagement;
import com.taxprep.api.entity.Message;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.repository.AppUserRepository;
import com.taxprep.api.repository.EngagementRepository;
import com.taxprep.api.repository.MessageRepository;
import com.taxprep.api.service.impl.MessageServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessageServiceImplTest {

    static final Instant NOW = Instant.parse("2027-02-01T15:00:00Z");

    @Mock MessageRepository messageRepository;
    @Mock EngagementRepository engagementRepository;
    @Mock AppUserRepository userRepository;
    MessageServiceImpl service;
    Engagement engagement;

    @BeforeEach
    void setUp() {
        service = new MessageServiceImpl(messageRepository, engagementRepository, userRepository, Clock.fixed(NOW, ZoneOffset.UTC));
        Client maria = new Client();
        maria.setClientType(ClientType.INDIVIDUAL);
        maria.setFirstName("Maria");
        maria.setLastName("Lopez");
        TaxService form1040 = new TaxService();
        form1040.setCode("1040");
        engagement = new Engagement();
        engagement.setId(4L);
        engagement.setClient(maria);
        engagement.setService(form1040);
        engagement.setTaxYear((short) 2026);
    }

    private Message message(boolean fromClient, String email, String name) {
        Message m = new Message();
        m.setId(1L);
        m.setEngagement(engagement);
        m.setFromClient(fromClient);
        m.setSenderEmail(email);
        m.setSenderName(name);
        m.setBody("Hello");
        m.setSentAt(NOW);
        return m;
    }

    @Test
    void staffSend_usesTheStaffNameAndMarksTheClientsMessagesRead() {
        when(engagementRepository.findById(4L)).thenReturn(Optional.of(engagement));
        AppUser sam = new AppUser();
        sam.setEmail("preparer@taxprep.test");
        sam.setFullName("Sam Rivera");
        when(userRepository.findByEmail("preparer@taxprep.test")).thenReturn(Optional.of(sam));
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        MessageResponse sent = service.staffSend(4L, "  Please send your ID.\n", "preparer@taxprep.test");

        assertThat(sent.senderName()).isEqualTo("Sam Rivera");
        assertThat(sent.fromClient()).isFalse();
        assertThat(sent.body()).isEqualTo("Please send your ID.");
        assertThat(sent.sentAt()).isEqualTo(NOW);
        verify(messageRepository).markRead(4L, true, NOW);
    }

    @Test
    void staffThread_marksClientMessagesRead() {
        when(engagementRepository.findById(4L)).thenReturn(Optional.of(engagement));
        when(messageRepository.findByEngagementIdOrderBySentAtAscIdAsc(4L))
            .thenReturn(List.of(message(true, "client@taxprep.test", "Maria Lopez")));

        assertThat(service.staffThread(4L)).singleElement()
            .satisfies(m -> assertThat(m.senderEmail()).isEqualTo("client@taxprep.test"));
        verify(messageRepository).markRead(4L, true, NOW);
    }

    @Test
    void staffThread_unknownEngagement_throws404() {
        when(engagementRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.staffThread(99L)).isInstanceOf(ResourceNotFoundException.class);
        verify(messageRepository, never()).markRead(any(), any(Boolean.class), any());
    }

    @Test
    void clientThread_hidesStaffEmailsAndMarksStaffMessagesRead() {
        when(messageRepository.findByEngagementIdOrderBySentAtAscIdAsc(4L)).thenReturn(List.of(
            message(false, "preparer@taxprep.test", "Sam Rivera"), message(true, "client@taxprep.test", "Maria Lopez")));

        List<MessageResponse> thread = service.clientThread(4L);

        assertThat(thread.get(0).senderEmail()).isNull();
        assertThat(thread.get(0).senderName()).isEqualTo("Sam Rivera");
        assertThat(thread.get(1).senderEmail()).isEqualTo("client@taxprep.test");
        verify(messageRepository).markRead(4L, false, NOW);
    }

    @Test
    void clientSend_storesTheClientName() {
        when(engagementRepository.findById(4L)).thenReturn(Optional.of(engagement));
        when(messageRepository.save(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        MessageResponse sent = service.clientSend(4L, "Uploaded!", "client@taxprep.test", "Maria Lopez");

        assertThat(sent.fromClient()).isTrue();
        assertThat(sent.senderName()).isEqualTo("Maria Lopez");
    }

    @Test
    void sendingAboutAnAnonymisedClient_throws409() {
        engagement.getClient().setAnonymised(true);
        when(engagementRepository.findById(4L)).thenReturn(Optional.of(engagement));

        assertThatThrownBy(() -> service.staffSend(4L, "Hi", "preparer@taxprep.test"))
            .isInstanceOf(BusinessRuleException.class);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void inbox_listsThreadsWithUnreadClientMessages() {
        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[]{4L, 2L, NOW});
        when(messageRepository.unreadFromClients()).thenReturn(rows);
        when(engagementRepository.findAllById(List.of(4L))).thenReturn(List.of(engagement));

        InboxItem item = service.inbox().getFirst();

        assertThat(item.clientName()).isEqualTo("Maria Lopez");
        assertThat(item.unread()).isEqualTo(2);
        assertThat(item.lastMessageAt()).isEqualTo(NOW);
    }

    @Test
    void unreadForClient_countsStaffMessages() {
        when(messageRepository.countByEngagementIdAndFromClientAndReadAtIsNull(4L, false)).thenReturn(3L);

        assertThat(service.unreadForClient(4L)).isEqualTo(3);
    }
}
