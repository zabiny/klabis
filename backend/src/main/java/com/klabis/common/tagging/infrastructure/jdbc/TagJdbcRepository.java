package com.klabis.common.tagging.infrastructure.jdbc;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
interface TagJdbcRepository extends CrudRepository<TagMemento, UUID> {
}
