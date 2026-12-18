-- The newest complete backup point, as the backup service reports it (TASK-133, DEC-163). The operations page and the
-- monitoring endpoint show its age; the command backup-status asks the backup target itself, so a lost host is noticed too.
-- One row: the name of the point, the moment of the database the point holds (the manifest "time") and the time of the
-- report. Only the backup service writes it, and only through the function below.
create table operations_backup_report (
    id smallint primary key check (id = 1),
    point text not null check (point ~ '^[0-9]{8}T[0-9]{6}Z$'),
    database_time timestamptz not null,
    reported_at timestamptz not null
);

-- The agreed way for the backup service to report a point. A report never moves the stored point back to an older database
-- time, and a time in the future is refused, so a wrong clock cannot make an old backup look young.
create function operations_backup_report(p_point text, p_database_time timestamptz) returns void
    language plpgsql security definer set search_path = pg_catalog, public as $$
begin
    if p_point is null or p_point !~ '^[0-9]{8}T[0-9]{6}Z$' then
        raise exception 'the name of a backup point is %', 'YYYYMMDDTHHMMSSZ' using errcode = '22023';
    end if;
    if p_database_time is null or p_database_time > clock_timestamp() + interval '5 minutes' then
        raise exception 'the database time of a backup point lies in the future' using errcode = '22023';
    end if;
    insert into operations_backup_report (id, point, database_time, reported_at)
        values (1, p_point, p_database_time, clock_timestamp())
        on conflict (id) do update
            set point = excluded.point, database_time = excluded.database_time, reported_at = excluded.reported_at
            where operations_backup_report.database_time < excluded.database_time;
end;
$$;

revoke execute on function operations_backup_report(text, timestamptz) from public;

-- Installations of the operations template have the roles; the demonstration has none and is not touched. The backup role
-- reports and reads nothing else; the runtime role only reads the row (TASK-137, N3 applies the same rule to the hold).
do $$
begin
    if exists (select from pg_roles where rolname = 'taskmanager_backup') then
        grant execute on function operations_backup_report(text, timestamptz) to taskmanager_backup;
    end if;
    if exists (select from pg_roles where rolname = 'taskmanager_app') then
        revoke insert, update, delete, truncate, references, trigger on operations_backup_report from taskmanager_app;
        grant select on operations_backup_report to taskmanager_app;
        revoke execute on function operations_backup_report(text, timestamptz) from taskmanager_app;
    end if;
end;
$$;
