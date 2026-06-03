package vn.pvk.financialledgerdemo.infrastructure.config;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;

import java.util.Set;

@Aspect
public class RecordValidationAspect {

    static volatile Validator validator;

    @Pointcut("execution((@vn.pvk.financialledgerdemo.domain.Validatable *).new(..))")
    public void validatableRecordConstruction() {
    }

    @After("validatableRecordConstruction()")
    public void validateAfterConstruction(JoinPoint joinPoint) {
        Object record = joinPoint.getThis();
        if (record == null || validator == null) {
            return;
        }
        Set<ConstraintViolation<Object>> violations = validator.validate(record);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }
    }
}
