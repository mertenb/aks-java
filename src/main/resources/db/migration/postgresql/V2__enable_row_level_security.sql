ALTER TABLE tenant ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_scope ON tenant
    USING (
        id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT
        OR COALESCE(current_setting('app.platform_admin', TRUE), 'false') = 'true'
    )
    WITH CHECK (
        id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT
        OR COALESCE(current_setting('app.platform_admin', TRUE), 'false') = 'true'
    );

ALTER TABLE tenantuser ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenantuser FORCE ROW LEVEL SECURITY;
CREATE POLICY tenantuser_scope ON tenantuser
    USING (
        tenant_id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT
        OR COALESCE(current_setting('app.platform_admin', TRUE), 'false') = 'true'
    )
    WITH CHECK (
        tenant_id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT
        OR COALESCE(current_setting('app.platform_admin', TRUE), 'false') = 'true'
    );

ALTER TABLE field ENABLE ROW LEVEL SECURITY;
ALTER TABLE field FORCE ROW LEVEL SECURITY;
CREATE POLICY field_tenant_scope ON field
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT);

ALTER TABLE action ENABLE ROW LEVEL SECURITY;
ALTER TABLE action FORCE ROW LEVEL SECURITY;
CREATE POLICY action_tenant_scope ON action
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT);

ALTER TABLE todo ENABLE ROW LEVEL SECURITY;
ALTER TABLE todo FORCE ROW LEVEL SECURITY;
CREATE POLICY todo_tenant_scope ON todo
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', TRUE), '')::BIGINT);
