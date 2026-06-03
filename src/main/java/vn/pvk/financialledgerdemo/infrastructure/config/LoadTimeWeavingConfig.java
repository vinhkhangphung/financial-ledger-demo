package vn.pvk.financialledgerdemo.infrastructure.config;

import jakarta.validation.Validator;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableLoadTimeWeaving;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("aspectj")
@EnableLoadTimeWeaving(aspectjWeaving = EnableLoadTimeWeaving.AspectJWeaving.ENABLED)
public class LoadTimeWeavingConfig implements InitializingBean {

    private final Validator validator;

    public LoadTimeWeavingConfig(Validator validator) {
        this.validator = validator;
    }

    @Override
    public void afterPropertiesSet() {
        RecordValidationAspect.validator = this.validator;
    }
}
