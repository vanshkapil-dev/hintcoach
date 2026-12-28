package dev.hintcoach.repository;

import dev.hintcoach.entity.CodeCheck;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CodeCheckRepository extends JpaRepository<CodeCheck, Long> {

	long countByUserId(Long userId);
}
