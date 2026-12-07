package de.berckemeyer.j25.aks.field;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FieldRepository extends JpaRepository<Field, Long> {
    List<Field> findByName(String name);
}
