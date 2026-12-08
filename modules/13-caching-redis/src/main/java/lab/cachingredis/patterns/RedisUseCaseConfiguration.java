package lab.cachingredis.patterns;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration(proxyBeanMethods = false)
public class RedisUseCaseConfiguration {
    @Bean
    public Clock redisUseCaseClock() {
        return Clock.systemUTC();
    }

    @Bean
    public RedisUseCases redisUseCases(
            RedisConnectionFactory factory,
            Clock clock,
            @Value("${lab.redis.namespace:redis-use-cases}") String namespace) {
        return new RedisUseCases(new StringRedisTemplate(factory), clock, namespace);
    }

    @Bean
    public RedisMessageListenerContainer dashboardSubscription(
            RedisConnectionFactory factory,
            DashboardListener listener,
            @Value("${lab.redis.namespace:redis-use-cases}") String namespace) {
        var container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.setMaxSubscriptionRegistrationWaitingTime(2000);
        container.setErrorHandler(
                error ->
                        System.getLogger(RedisUseCaseConfiguration.class.getName())
                                .log(
                                        System.Logger.Level.ERROR,
                                        "Dashboard subscription failed",
                                        error));
        container.addMessageListener(
                (message, pattern) ->
                        listener.changed(
                                UUID.fromString(
                                        new String(message.getBody(), StandardCharsets.UTF_8))),
                new ChannelTopic(namespace + ":dashboard"));
        return container;
    }

    @FunctionalInterface
    public interface DashboardListener {
        void changed(UUID productId);
    }
}
