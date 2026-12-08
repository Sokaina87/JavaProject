package com.cyberguard.repository;

import com.cyberguard.model.DataSource;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DataSourceRepository extends JpaRepository<DataSource, Long> {
    Optional<DataSource> findFirstByType(String type);
    List<DataSource> findAllByOrderByIdAsc();
    long countByEnabled(boolean enabled);
}
