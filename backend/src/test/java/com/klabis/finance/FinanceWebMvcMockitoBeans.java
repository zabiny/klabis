package com.klabis.finance;

import com.klabis.finance.application.DepositPort;
import com.klabis.finance.application.ChargePort;
import com.klabis.finance.application.ReversePort;
import com.klabis.finance.application.TransactionQueryPort;
import com.klabis.finance.application.ViewableAccountsPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Mocks the primary ports required by the web beans of the finance module (member account controller).
 * {@code FinanceAccountLinkSupport} is deliberately not mocked: the real implementation is a web bean of this module
 * and is loaded together with it (e.g. via {@code extraIncludes = "finance"} in the events slice).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@MockitoBean(types = {
        DepositPort.class,
        ChargePort.class,
        ReversePort.class,
        TransactionQueryPort.class,
        ViewableAccountsPort.class
})
public @interface FinanceWebMvcMockitoBeans {
}
