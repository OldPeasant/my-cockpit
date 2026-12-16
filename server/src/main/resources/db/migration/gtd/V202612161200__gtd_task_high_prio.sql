-- The high prio flag of a task (SPEC.md §5.2): set while not null, holding the time it was set, so clients can show its
-- age and sort by it.
alter table task
    add column high_prio_since timestamptz;
