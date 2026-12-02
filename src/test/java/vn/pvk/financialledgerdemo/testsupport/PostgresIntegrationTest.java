package vn.pvk.financialledgerdemo.testsupport;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/forbidden_test_database",
        "spring.datasource.username=forbidden",
        "spring.datasource.password=forbidden"
})
@Import(PostgresTestContainerConfiguration.class)
public @interface PostgresIntegrationTest {
}
