package org.example.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "comparison_reports")
public class ComparisonReportsEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "version_a_id", nullable = false)
    private AreaVersionEntity areaVersionOne;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "version_b_id", nullable = false)
    private AreaVersionEntity areaVersionTwo;

    @Column(name = "r_value", nullable = false, precision = 10, scale = 3)
    private BigDecimal r;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "both_hit_count", nullable = false)
    private int bothHitCount;

    @Column(name = "both_miss_count", nullable = false)
    private int bothMissCount;

    @Column(name = "became_hit_count", nullable = false)
    private int becameHitCount;

    @Column(name = "became_miss_count", nullable = false)
    private int becameMissCount;

    @OneToMany(
            mappedBy = "report",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<ComparisonPointEntity> points = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
    }

    public ComparisonReportsEntity(
            UserEntity user,
            AreaVersionEntity areaVersionOne,
            AreaVersionEntity areaVersionTwo,
            BigDecimal r
    ) {
        this.user = user;
        this.areaVersionOne = areaVersionOne;
        this.areaVersionTwo = areaVersionTwo;
        this.r = r;
    }

    public void addPoint(ComparisonPointEntity point) {
        points.add(point);
        point.setReport(this);
    }
}