package lab.springtransactions;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.annotation.PostConstruct;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class TransactionProxyBoundaryTest {

    @Test
    void managedCall_entersProxyAndStartsTransaction() {
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var service = context.getBean(ProbeService.class);
            assertThat(service.transactionActive()).isTrue();
        }
    }

    @Test
    void manuallyConstructedObject_hasNoTransactionProxy() {
        var service = new ProbeService();
        assertThat(service.transactionActive()).isFalse();
    }

    @Test
    void selfInvocation_doesNotApplyInnerAnnotation() {
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var service = context.getBean(ProbeService.class);
            assertThat(service.selfInvoke()).isFalse();
        }
    }

    @Test
    void privateMethod_isNotIntercepted() {
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var service = context.getBean(ProbeService.class);
            assertThat(service.callPrivate()).isFalse();
        }
    }

    @Test
    void finalMethod_isNotInterceptedByClassProxy() {
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            var service = context.getBean(ProbeService.class);
            assertThat(service.finalMethod()).isFalse();
        }
    }

    @Test
    void startupCallback_selfCallHasNoAdvice_butLaterCollaboratorCallDoes() {
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            assertThat(context.getBean(StartupProbe.class).observedTransaction()).isFalse();
            assertThat(context.getBean(StartupCoordinator.class).observedTransaction()).isTrue();
        }
    }

    public static class ProbeService {
        @Transactional
        public boolean transactionActive() {
            return TransactionSynchronizationManager.isActualTransactionActive();
        }

        public boolean selfInvoke() {
            return transactionActive();
        }

        public boolean callPrivate() {
            return privateMethod();
        }

        @Transactional
        private boolean privateMethod() {
            return TransactionSynchronizationManager.isActualTransactionActive();
        }

        @Transactional
        public final boolean finalMethod() {
            return TransactionSynchronizationManager.isActualTransactionActive();
        }
    }

    public static class StartupProbe {
        private boolean observed;

        @PostConstruct
        public void init() {
            observed = load();
        }

        @Transactional
        public boolean load() {
            return TransactionSynchronizationManager.isActualTransactionActive();
        }

        public boolean observedTransaction() {
            return observed;
        }
    }

    public static class StartupCoordinator implements SmartInitializingSingleton {
        private final ProbeService service;
        private boolean observed;

        public StartupCoordinator(ProbeService service) {
            this.service = service;
        }

        @Override
        public void afterSingletonsInstantiated() {
            observed = service.transactionActive();
        }

        public boolean observedTransaction() {
            return observed;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class Config {
        @Bean
        ProbeService probeService() {
            return new ProbeService();
        }

        @Bean
        StartupProbe startupProbe() {
            return new StartupProbe();
        }

        @Bean
        StartupCoordinator startupCoordinator(ProbeService service) {
            return new StartupCoordinator(service);
        }

        @Bean
        ProbeTransactionManager transactionManager() {
            return new ProbeTransactionManager();
        }
    }

    static class ProbeTransactionManager extends AbstractPlatformTransactionManager {
        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {}

        @Override
        protected void doCommit(DefaultTransactionStatus status) {}

        @Override
        protected void doRollback(DefaultTransactionStatus status) {}
    }
}
