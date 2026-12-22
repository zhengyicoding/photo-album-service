package com.example.album.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Locale;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.support.ProxyDataSource;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Counts JDBC statement executions as {@code album.db.statements} (SPEC §4.3), via datasource-proxy
 * around the pool. One execution is one client round trip: a whole {@code executeBatch} counts
 * once, however many rows (and, after pgjdbc's {@code reWriteBatchedInserts}, however many
 * multi-row statements) it carries. Tags: {@code type} (select, insert, update, delete, other) and
 * {@code batch} (true, false).
 *
 * <p>pg_stat_statements counts server-side statements instead; load-tests/insert-heavy.sh records
 * both.
 */
@Configuration(proxyBeanMethods = false)
public class DbMetricsConfig {

  @Bean
  static BeanPostProcessor statementCountingDataSource(ObjectProvider<MeterRegistry> meters) {
    return new BeanPostProcessor() {
      @Override
      public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof DataSource ds && !(bean instanceof ProxyDataSource)) {
          return ProxyDataSourceBuilder.create(ds)
              .name(beanName)
              .listener(new StatementCounter(meters))
              .build();
        }
        return bean;
      }
    };
  }

  /** One increment per execution; meters are looked up lazily (the registry may come later). */
  static final class StatementCounter implements QueryExecutionListener {

    private final ObjectProvider<MeterRegistry> meters;

    StatementCounter(ObjectProvider<MeterRegistry> meters) {
      this.meters = meters;
    }

    @Override
    public void beforeQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {}

    @Override
    public void afterQuery(ExecutionInfo execInfo, List<QueryInfo> queryInfoList) {
      MeterRegistry registry = meters.getIfAvailable();
      if (registry == null) {
        return;
      }
      String sql = queryInfoList.isEmpty() ? "" : queryInfoList.getFirst().getQuery();
      Counter.builder("album.db.statements")
          .description("JDBC statement executions (client round trips); a batch counts once")
          .tag("type", type(sql))
          .tag("batch", Boolean.toString(execInfo.isBatch()))
          .register(registry)
          .increment();
    }

    static String type(String sql) {
      String s = sql.stripLeading().toLowerCase(Locale.ROOT);
      for (String t : List.of("select", "insert", "update", "delete")) {
        if (s.startsWith(t)) {
          return t;
        }
      }
      return "other";
    }
  }
}
