package com.klef.soa.sdp.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TransactionRunner {

    @Transactional
    public void runInTransaction(Runnable action) {
        action.run();
    }
}
