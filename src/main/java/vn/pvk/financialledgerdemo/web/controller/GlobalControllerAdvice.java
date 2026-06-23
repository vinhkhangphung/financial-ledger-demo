package vn.pvk.financialledgerdemo.web.controller;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import vn.pvk.financialledgerdemo.infrastructure.eventstore.OptimisticConcurrencyException;

@ControllerAdvice
@Slf4j
public class GlobalControllerAdvice {

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ModelAndView handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Bad request: {}", ex.getMessage());
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("errorTitle", "Bad Request");
        mav.addObject("errorMessage", ex.getMessage());
        mav.setStatus(HttpStatus.BAD_REQUEST);
        return mav;
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleIllegalState(IllegalStateException ex) {
        log.warn("Conflict: {}", ex.getMessage());
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("errorTitle", "Conflict");
        mav.addObject("errorMessage", ex.getMessage());
        mav.setStatus(HttpStatus.CONFLICT);
        return mav;
    }

    @ExceptionHandler(OptimisticConcurrencyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ModelAndView handleConcurrency(OptimisticConcurrencyException ex) {
        log.warn("Optimistic concurrency failure: {}", ex.getMessage());
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("errorTitle", "Conflict");
        mav.addObject("errorMessage", "This record was modified by another user. Please refresh and try again.");
        mav.setStatus(HttpStatus.CONFLICT);
        return mav;
    }

    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ModelAndView handleConstraintViolation(ConstraintViolationException ex) {
        log.warn("Validation failure: {}", ex.getMessage());
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("errorTitle", "Validation Error");
        mav.addObject("errorMessage", ex.getMessage());
        mav.setStatus(HttpStatus.BAD_REQUEST);
        return mav;
    }

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ModelAndView handleNotFound(NoResourceFoundException ex) {
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("errorTitle", "Not Found");
        mav.addObject("errorMessage", "The requested page was not found.");
        mav.setStatus(HttpStatus.NOT_FOUND);
        return mav;
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ModelAndView handleGeneral(Exception ex) {
        log.error("Unexpected error", ex);
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("errorTitle", "Internal Server Error");
        mav.addObject("errorMessage", "An unexpected error occurred. Please try again later.");
        mav.setStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        return mav;
    }
}
