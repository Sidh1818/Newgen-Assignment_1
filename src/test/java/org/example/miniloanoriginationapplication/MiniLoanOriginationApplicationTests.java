package org.example.miniloanoriginationapplication;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Needs the MySQL database from application.properties. Console and schedulers are switched off for the test. */
@SpringBootTest(properties = {
        "loan.console.enabled=false",
        "loan.utility.enabled=false",
        "loan.core-push.enabled=false"
})
class MiniLoanOriginationApplicationTests {

    @Test
    void contextLoads() {
    }

}
