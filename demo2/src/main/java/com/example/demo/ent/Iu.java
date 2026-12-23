package com.example.demo.ent;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.OneToOne;
import org.springframework.data.annotation.Id;

import java.util.UUID;

@Entity
public class Iu {

    @Id
    @GeneratedValue
    private UUID id;

    @OneToOne()
    private Us us;
}
