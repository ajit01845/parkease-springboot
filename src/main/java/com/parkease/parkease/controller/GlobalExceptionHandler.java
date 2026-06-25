package com.parkease.parkease.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

   @ExceptionHandler(UnexpectedRollbackException.class)
public String handleUnexpectedRollbackException(
        UnexpectedRollbackException ex,
        RedirectAttributes ra) {

    ex.printStackTrace();

    ra.addFlashAttribute("error",
            ex.getMostSpecificCause() != null
                    ? ex.getMostSpecificCause().getMessage()
                    : ex.getMessage());

    return "redirect:/user/book-parking";
}

    @ExceptionHandler(TransactionSystemException.class)
    public String handleTransactionException(TransactionSystemException ex, 
                                             RedirectAttributes ra) {
        log.error("Transaction system error: {}", ex.getMessage(), ex);
        ra.addFlashAttribute("error", "A system error occurred while processing your request. Please try again.");
        return "redirect:/user/book-parking";
    }

    @ExceptionHandler(Exception.class)
    public String handleGenericException(Exception ex, 
                                         RedirectAttributes ra) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        ra.addFlashAttribute("error", "An unexpected error occurred. Please try again later.");
        return "redirect:/user/book-parking";
    }
}
