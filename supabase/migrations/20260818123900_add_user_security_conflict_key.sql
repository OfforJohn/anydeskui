alter table public.user_security
    add constraint user_security_device_security_type_key
    unique (device_id, security_type);