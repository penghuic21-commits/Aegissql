package com.aegissql.mapper;

import com.aegissql.BackendJavaApplication;
import com.aegissql.mapper.DatasourceConfigMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(
        classes = BackendJavaApplication.class,
        properties = "spring.sql.init.mode=never"
)
@ActiveProfiles("local")
class DatasourceConfigMapperTest {

    @Autowired
    private DatasourceConfigMapper datasourceConfigMapper;

    @Test
    void shouldQueryDatasourceConfig() {
        var result = datasourceConfigMapper.findByTenantAndKey(
                "__test_tenant__",
                "__test_datasource__"
        );

        assertNull(result);
    }
}