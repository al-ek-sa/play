package com.example.demo.ent;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "us")
public class Us {

    @Id
    @GeneratedValue(type = )
    private UUID id;
}
