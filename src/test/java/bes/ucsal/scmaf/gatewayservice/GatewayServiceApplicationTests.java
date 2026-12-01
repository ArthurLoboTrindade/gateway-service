package bes.ucsal.scmaf.gatewayservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = "eureka.client.enabled=false")
@ActiveProfiles("dev")
class GatewayServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
