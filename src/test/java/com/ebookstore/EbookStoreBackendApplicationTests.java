package com.ebookstore;

import com.ebookstore.auth.repository.UserRepository;
import com.ebookstore.cart.repository.CartRepository;
import com.ebookstore.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
class EbookStoreBackendApplicationTests {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void contextLoadsWithRequiredBeans() {
        assertNotNull(applicationContext);
        assertNotNull(applicationContext.getBean(UserRepository.class));
        assertNotNull(applicationContext.getBean(CartRepository.class));
        assertNotNull(applicationContext.getBean(SecurityConfig.class));
    }
}