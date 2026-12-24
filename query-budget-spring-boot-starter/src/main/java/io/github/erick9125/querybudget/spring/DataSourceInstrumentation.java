package io.github.erick9125.querybudget.spring;

import io.github.erick9125.querybudget.jdbc.QueryBudgetDataSource;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import javax.sql.DataSource;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.BeanClassLoaderAware;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.util.ClassUtils;

/**
 * Routes the connections of every {@link DataSource} bean through an instrumented data source.
 *
 * <p>The bean keeps its class whenever that class can be extended, so it can still be injected as,
 * for example, {@code HikariDataSource}. Otherwise it keeps all its interfaces.
 */
final class DataSourceInstrumentation implements BeanPostProcessor, BeanClassLoaderAware {

  private static final String GET_CONNECTION = "getConnection";
  private static final String SCOPED_TARGET_PREFIX = "scopedTarget.";

  private ClassLoader classLoader = ClassUtils.getDefaultClassLoader();

  @Override
  public void setBeanClassLoader(ClassLoader classLoader) {
    this.classLoader = classLoader;
  }

  @Override
  public Object postProcessAfterInitialization(Object bean, String beanName) {
    if (!(bean instanceof DataSource dataSource)) {
      return bean;
    }
    DataSource instrumented = QueryBudgetDataSource.wrap(dataSource, dataSourceName(beanName));
    MethodInterceptor advice =
        invocation -> {
          if (!invocation.getMethod().getName().equals(GET_CONNECTION)) {
            return invocation.proceed();
          }
          Object[] arguments = invocation.getArguments();
          return arguments.length == 0
              ? instrumented.getConnection()
              : instrumented.getConnection((String) arguments[0], (String) arguments[1]);
        };
    ProxyFactory factory = new ProxyFactory(dataSource);
    factory.setProxyTargetClass(canBeExtended(dataSource.getClass()));
    factory.addAdvice(advice);
    return factory.getProxy(classLoader);
  }

  private static String dataSourceName(String beanName) {
    return beanName.startsWith(SCOPED_TARGET_PREFIX)
        ? beanName.substring(SCOPED_TARGET_PREFIX.length())
        : beanName;
  }

  private static boolean canBeExtended(Class<?> type) {
    // A final getConnection() would bypass the proxy and its queries would not be captured.
    return !Modifier.isFinal(type.getModifiers())
        && !Modifier.isPrivate(type.getModifiers())
        && Arrays.stream(type.getMethods())
            .filter(method -> method.getName().equals(GET_CONNECTION))
            .map(Method::getModifiers)
            .noneMatch(Modifier::isFinal);
  }
}
