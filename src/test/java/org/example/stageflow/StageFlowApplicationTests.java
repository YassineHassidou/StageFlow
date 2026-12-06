package org.example.stageflow;

import com.stageflow.StageFlowApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(classes = StageFlowApplication.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:stageflow_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class StageFlowApplicationTests {

    @Test
    void contextLoads() {
    }

}
