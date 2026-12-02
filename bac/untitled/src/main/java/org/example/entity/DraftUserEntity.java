package org.example.entity;


import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "draft_author",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_draft_author_author",
                        columnNames = "author_id"
                )
        }
)
public class DraftUserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @Version
    @Column(name = "lock_version", nullable = false)
    private long version;

    @Column(
            name = "offset_x",
            nullable = false,
            precision = 10,
            scale = 3
    )
    private BigDecimal x;

    @Column(
            name = "offset_y",
            nullable = false,
            precision = 10,
            scale = 3
    )
    private BigDecimal y;

    @Column(
            name = "offset_r",
            nullable = false,
            precision = 10,
            scale = 3
    )
    private BigDecimal r;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, unique = true)
    private UserEntity user;

    public DraftUserEntity(
            BigDecimal x,
            BigDecimal y,
            BigDecimal r,
            UserEntity user
    ) {
        this.x = x;
        this.y = y;
        this.r = r;
        this.user = user;
    }
}
