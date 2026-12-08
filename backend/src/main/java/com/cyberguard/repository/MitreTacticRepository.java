package com.cyberguard.repository;

import com.cyberguard.model.MitreTactic;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MitreTacticRepository extends JpaRepository<MitreTactic, String> {
    List<MitreTactic> findAllByOrderByOrderIndexAsc();
}
