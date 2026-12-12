package com.klabis.membershipfees.infrastructure.jdbc;

import com.klabis.membershipfees.domain.YearlyFeeChargeMarkerRepository;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jmolecules.ddd.annotation.Repository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

@SecondaryAdapter
@Repository
class YearlyFeeChargeMarkerRepositoryAdapter implements YearlyFeeChargeMarkerRepository {

    private static final Logger log = LoggerFactory.getLogger(YearlyFeeChargeMarkerRepositoryAdapter.class);

    private final JdbcTemplate jdbcTemplate;
    private final JdbcAggregateTemplate jdbcAggregateTemplate;

    YearlyFeeChargeMarkerRepositoryAdapter(JdbcTemplate jdbcTemplate, JdbcAggregateTemplate jdbcAggregateTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.jdbcAggregateTemplate = jdbcAggregateTemplate;
    }

    @Override
    public boolean existsByMemberIdAndYear(MemberId memberId, int year) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM membershipfees.yearly_fee_charge_marker WHERE member_id = ? AND charge_year = ?",
                Integer.class, memberId.value(), year);
        return count != null && count > 0;
    }

    @Override
    public void markCharged(MemberId memberId, int year) {
        try {
            jdbcAggregateTemplate.insert(new YearlyFeeChargeMarkerMemento(memberId.value(), year));
        } catch (DataIntegrityViolationException e) {
            log.debug("Yearly fee charge marker already exists for member {} year {} — ignoring duplicate", memberId, year);
        }
    }
}
