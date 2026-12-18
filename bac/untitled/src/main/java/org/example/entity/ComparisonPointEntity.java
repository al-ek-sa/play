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
@Table(name = "comparison_points")
public class ComparisonPointEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private ComparisonReportsEntity report;

    @Column(name = "x", nullable = false, precision = 10, scale = 4)
    private BigDecimal x;

    @Column(name = "y", nullable = false, precision = 10, scale = 4)
    private BigDecimal y;

    @Column(name = "result_a", nullable = false)
    private boolean resultA;

    @Column(name = "result_b", nullable = false)
    private boolean resultB;

    public ComparisonPointEntity(
            BigDecimal x,
            BigDecimal y,
            boolean resultA,
            boolean resultB
    ) {
        this.x = x;
        this.y = y;
        this.resultA = resultA;
        this.resultB = resultB;
    }
}