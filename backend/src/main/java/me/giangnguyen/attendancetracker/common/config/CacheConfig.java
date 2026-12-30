package me.giangnguyen.attendancetracker.common.config;

import me.giangnguyen.attendancetracker.attendance.dto.AttendanceSettingsResponse;
import me.giangnguyen.attendancetracker.form.dto.FormListItemResponse;
import me.giangnguyen.attendancetracker.project.dto.ProjectOption;
import me.giangnguyen.attendancetracker.user.dto.SignupOptions;
import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;

/** Caches lists that rarely change. The order makes evictions run after the commit and reads after @PreAuthorize. */
@Configuration
@EnableCaching(order = Ordered.LOWEST_PRECEDENCE - 1)
public class CacheConfig implements CachingConfigurer {
    private static final Duration LIFETIME = Duration.ofHours(1);

    @Bean
    RedisCacheManagerBuilderCustomizer cacheTypes(JsonMapper jsonMapper,
                                                   RedisConnectionFactory redisConnectionFactory) {
        var types = jsonMapper.getTypeFactory();
        return builder -> builder
                // Evictions run in the background by default, so a reload right after an edit could show old data.
                .cacheWriter(RedisCacheWriter.create(redisConnectionFactory,
                        RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites))
                .withCacheConfiguration("forms", store(jsonMapper,
                        types.constructCollectionType(List.class, FormListItemResponse.class)))
                .withCacheConfiguration("projectOptions", store(jsonMapper,
                        types.constructCollectionType(List.class, ProjectOption.class)))
                .withCacheConfiguration("signupOptions", store(jsonMapper,
                        types.constructType(SignupOptions.class)))
                .withCacheConfiguration("attendanceSettings", store(jsonMapper,
                        types.constructType(AttendanceSettingsResponse.class)));
    }

    // Without Redis, callers read the database instead of failing.
    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }

    private RedisCacheConfiguration store(JsonMapper jsonMapper, JavaType type) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(LIFETIME)
                .serializeValuesWith(SerializationPair.fromSerializer(
                        new JacksonJsonRedisSerializer<>(jsonMapper, type)));
    }
}
