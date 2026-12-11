package com.klabis.common.settings;

import org.jmolecules.ddd.annotation.Repository;
import org.springframework.data.repository.CrudRepository;

@Repository
interface SystemSettingJdbcRepository extends CrudRepository<SystemSettingMemento, String> {
}
