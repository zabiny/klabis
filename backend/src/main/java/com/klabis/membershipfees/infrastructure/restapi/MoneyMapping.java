package com.klabis.membershipfees.infrastructure.restapi;

import com.klabis.common.domain.Money;

interface MoneyMapping {

    default String toText(Money money) {
        return money == null ? null : money.format();
    }
}
