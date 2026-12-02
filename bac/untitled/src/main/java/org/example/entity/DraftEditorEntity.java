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
        name = "draft_editor",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_draft_author_author",
                        columnNames = "author_id"
                )
        }
)
public class DraftEditorEntity {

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
    private BigDecimal offsetX;

    @Column(
            name = "offset_y",
            nullable = false,
            precision = 10,
            scale = 3
    )
    private BigDecimal offsetY;

    @Column(
            name = "rotation",
            nullable = false,
            precision = 10,
            scale = 3
    )
    private BigDecimal rotation;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, unique = true)
    private UserEntity editor;

    public DraftEditorEntity(
            BigDecimal offsetX,
            BigDecimal offsetY,
            BigDecimal rotation,
            UserEntity editor
    ) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.rotation = rotation;
        this.editor = editor;
    }
}