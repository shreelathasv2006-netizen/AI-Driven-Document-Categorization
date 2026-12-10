package com.college.doccategorization.repository;

import com.college.doccategorization.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for {@link Document} records.
 */
@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    Optional<Document> findByStoredFilename(String storedFilename);

    Optional<Document> findByOriginalFilenameIgnoreCase(String originalFilename);
}
