CREATE TABLE IF NOT EXISTS comparison_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    version_a_id UUID NOT NULL,
    version_b_id UUID NOT NULL,
    r_value NUMERIC(10, 3) NOT NULL,

    both_hit_count INTEGER NOT NULL DEFAULT 0,
    both_miss_count INTEGER NOT NULL DEFAULT 0,
    became_hit_count INTEGER NOT NULL DEFAULT 0,
    became_miss_count INTEGER NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_comparison_reports_user
        FOREIGN KEY (user_id) REFERENCES users(id),

    CONSTRAINT fk_comparison_reports_version_a
        FOREIGN KEY (version_a_id) REFERENCES area_versions(id),

    CONSTRAINT fk_comparison_reports_version_b
        FOREIGN KEY (version_b_id) REFERENCES area_versions(id),

    CONSTRAINT chk_comparison_reports_counts CHECK (
        both_hit_count >= 0
        AND both_miss_count >= 0
        AND became_hit_count >= 0
        AND became_miss_count >= 0
    )
);

CREATE INDEX IF NOT EXISTS idx_comparison_reports_user_created_at
    ON comparison_reports(user_id, created_at DESC);