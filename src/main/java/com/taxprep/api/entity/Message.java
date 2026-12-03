package com.taxprep.api.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** A message in an engagement's thread, written by the client or by someone at the firm. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "message")
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "engagement_id")
    private Engagement engagement;

    @Column(nullable = false)
    private boolean fromClient;

    @Column(nullable = false)
    private String senderEmail;

    @Column(nullable = false, length = 200)
    private String senderName;

    @Column(nullable = false, length = 4000)
    private String body;

    @Column(nullable = false)
    private Instant sentAt;

    private Instant readAt;
}
