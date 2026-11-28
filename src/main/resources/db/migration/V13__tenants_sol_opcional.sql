-- V13: la clave SOL deja de ser obligatoria al crear la empresa.
-- El panel y la consola de plataforma registran la empresa primero (RUC, razón social, plan) y cargan el usuario y la
-- clave SOL después en PUT tenants/{id}/credenciales/sol. Con NOT NULL el alta fallaba con
-- «null value in column "sol_user" violates not-null constraint». Una empresa sin SOL no puede enviar a SUNAT
-- (SunatSender / GreClient la tratan como vacía) hasta que se configure.
ALTER TABLE tenants ALTER COLUMN sol_user DROP NOT NULL;
ALTER TABLE tenants ALTER COLUMN sol_pass DROP NOT NULL;
