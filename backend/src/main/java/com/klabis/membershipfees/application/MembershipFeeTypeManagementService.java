package com.klabis.membershipfees.application;

import com.klabis.finance.domain.Money;
import com.klabis.membershipfees.MembershipFeeTypeId;
import com.klabis.membershipfees.domain.MembershipPaymentRule;
import com.klabis.membershipfees.domain.MembershipFeeType;
import com.klabis.membershipfees.domain.MembershipFeeTypeRepository;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class MembershipFeeTypeManagementService implements MembershipFeeTypeManagementPort {

    private final MembershipFeeTypeRepository repository;

    MembershipFeeTypeManagementService(MembershipFeeTypeRepository repository) {
        this.repository = repository;
    }

    @Transactional
    @Override
    public MembershipFeeTypeId createFeeType(CreateTypeCommand command) {
        MembershipFeeType type = MembershipFeeType.create(command.name(), command.yearlyFee().toMoney());
        return repository.save(type).getId();
    }

    @Transactional
    @Override
    public void editFeeType(MembershipFeeTypeId id, EditTypeCommand command) {
        Money yearlyFee = command.yearlyFee() != null ? command.yearlyFee().toMoney() : null;
        // the rules of the request are validated although editing the type leaves its rules alone
        if (command.rules() != null) {
            command.rules().forEach(PaymentRuleInput::toRule);
        }
        MembershipFeeType type = loadType(id);
        if (command.name() != null) {
            type.editName(command.name());
        }
        if (yearlyFee != null) {
            type.editYearlyFee(yearlyFee);
        }
        repository.save(type);
    }

    @Transactional(readOnly = true)
    @Override
    public MembershipFeeType getFeeType(MembershipFeeTypeId id) {
        return loadType(id);
    }

    @Transactional(readOnly = true)
    @Override
    public List<MembershipFeeType> listFeeTypes() {
        return repository.findAll();
    }

    @Transactional
    @Override
    public void addRule(MembershipFeeTypeId typeId, AddRuleCommand command) {
        MembershipPaymentRule rule = command.rule().toRule();
        MembershipFeeType type = loadType(typeId);
        type.addRule(rule);
        repository.save(type);
    }

    @Transactional
    @Override
    public void editRule(MembershipFeeTypeId typeId, EditRuleCommand command) {
        MembershipPaymentRule.RuleValue newValue = command.newValue().toRuleValue();
        MembershipFeeType type = loadType(typeId);
        type.editRuleValue(command.eventTypeId(), command.rankingShortName(), newValue);
        repository.save(type);
    }

    @Transactional
    @Override
    public void removeRule(MembershipFeeTypeId typeId, RemoveRuleCommand command) {
        MembershipFeeType type = loadType(typeId);
        type.removeRule(command.eventTypeId(), command.rankingShortName());
        repository.save(type);
    }

    @Transactional
    @Override
    public void deleteFeeType(MembershipFeeTypeId id) {
        loadType(id);
        repository.delete(id);
    }

    private MembershipFeeType loadType(MembershipFeeTypeId id) {
        return repository.findById(id)
                .orElseThrow(() -> new MembershipFeeTypeNotFoundException(id));
    }
}
