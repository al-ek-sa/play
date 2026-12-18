import org.springframework.stereotype.Indexed;

import javax.annotation.processing.Generated;
import java.time.Instant;
import java.util.UUID;


@Entity
@Table (
        name = "product",
        @Indexed(name = "product", column = "name")
)
public class ProductEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "key", nullable = false)
    private UUID indempotentKey;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "price", nullable = false)
    private long price;

    @Column(name = "createdBy", nullable = false)
    private Instant createdBy;

    @Column(name = "updateBy", nullable = false)
    private Instant updateBy;

    public ProductEntity(){}
}