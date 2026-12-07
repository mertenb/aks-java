package de.berckemeyer.j25.aks.action;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ActionRepository extends JpaRepository<Action, Long> {
    List<Action> findByName(String name);

    List<Action> findByFieldId(Long fieldId);
}
