package lab.springtransactions.questions;

import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement
public class PropagationJdbcExample {

    @Bean
    PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    AuditService auditService(JdbcTemplate jdbc) {
        return new AuditService(jdbc);
    }

    @Bean
    OrderService orderService(JdbcTemplate jdbc, AuditService audit) {
        return new OrderService(jdbc, audit);
    }

    public static void createTables(JdbcTemplate jdbc) {
        jdbc.execute("create table propagation_orders (id varchar(100) primary key)");
        jdbc.execute("create table propagation_audit (message varchar(100) not null)");
    }

    public static class AuditFailure extends RuntimeException {}

    public static class OuterFailure extends RuntimeException {}

    public static class AuditService {
        private final JdbcTemplate jdbc;

        public AuditService(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        @Transactional(propagation = Propagation.REQUIRED)
        public void required(String message, boolean fail) {
            record(message, fail);
        }

        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void requiresNew(String message, boolean fail) {
            record(message, fail);
        }

        @Transactional(propagation = Propagation.SUPPORTS)
        public void supports(String message, boolean fail) {
            record(message, fail);
        }

        @Transactional(propagation = Propagation.MANDATORY)
        public void mandatory(String message, boolean fail) {
            record(message, fail);
        }

        @Transactional(propagation = Propagation.NOT_SUPPORTED)
        public void notSupported(String message, boolean fail) {
            record(message, fail);
        }

        @Transactional(propagation = Propagation.NEVER)
        public void never(String message, boolean fail) {
            record(message, fail);
        }

        @Transactional(propagation = Propagation.NESTED)
        public void nested(String message, boolean fail) {
            record(message, fail);
        }

        private void record(String message, boolean fail) {
            jdbc.update("insert into propagation_audit(message) values (?)", message);
            if (fail) {
                throw new AuditFailure();
            }
        }
    }

    public static class OrderService {
        private final JdbcTemplate jdbc;
        private final AuditService audit;

        public OrderService(JdbcTemplate jdbc, AuditService audit) {
            this.jdbc = jdbc;
            this.audit = audit;
        }

        @Transactional
        public void placeOrder(
                String orderId, Propagation mode, boolean failInner, boolean failOuter) {
            jdbc.update("insert into propagation_orders(id) values (?)", orderId);
            try {
                switch (mode) {
                    case REQUIRED -> audit.required(orderId, failInner);
                    case REQUIRES_NEW -> audit.requiresNew(orderId, failInner);
                    case SUPPORTS -> audit.supports(orderId, failInner);
                    case MANDATORY -> audit.mandatory(orderId, failInner);
                    case NOT_SUPPORTED -> audit.notSupported(orderId, failInner);
                    case NEVER -> audit.never(orderId, failInner);
                    case NESTED -> audit.nested(orderId, failInner);
                }
            } catch (AuditFailure expected) {
                if (failOuter) {
                    throw new OuterFailure();
                }
            }
            if (failOuter) {
                throw new OuterFailure();
            }
        }
    }
}
