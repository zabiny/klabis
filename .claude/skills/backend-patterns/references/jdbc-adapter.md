# JDBC Infrastructure Adapter

Persistence via the memento pattern: a `@Table` memento class carries the flattened row, the
repository adapter implements the domain port, and Spring Data provides the query interface.


## Memento Class

```java
@Table("members")
class MemberMemento implements Persistable<UUID> {

    @Id @Column("id") private UUID id;

    // Flattened value objects — no nested objects in DB
    @Column("first_name") private String firstName;
    @Column("email") private String email;
    @Column("street") private String street;   // from Address VO

    // Audit (Spring Data auditing)
    @CreatedDate @Column("created_at") private Instant createdAt;
    @LastModifiedDate @Column("modified_at") private Instant lastModifiedAt;
    @Version @Column("version") private Long version;

    @Transient private Member member;   // Domain reference for event delegation
    @Transient private boolean isNew = true;

    // Domain → Memento (save path)
    public static MemberMemento from(Member member) {
        MemberMemento m = new MemberMemento();
        m.id = member.getId().value();
        m.firstName = member.getPersonalInformation().getName().firstName();
        m.email = member.getEmail().value();
        m.member = member;
        m.version = member.getVersion();   // without it the update is refused, see domain-layer.md
        m.isNew = (member.getAuditMetadata() == null);
        return m;
    }

    // Memento → Domain (load path) via Member.reconstruct()
    public Member toMember() {
        return Member.reconstruct(new MemberId(this.id), ...);
    }

    // Domain event delegation (Spring Modulith mechanism)
    @DomainEvents
    public List<Object> getDomainEvents() {
        return this.member != null ? this.member.getDomainEvents() : List.of();
    }

    @AfterDomainEventPublication
    public void clearDomainEvents() {
        if (this.member != null) this.member.clearDomainEvents();
    }

    @Override
    public boolean isNew() { return this.isNew; }
}
```

## Repository Adapter

The adapter only translates between port and Spring Data. Rules for what it must not do:
- **No time.** Adapters never read a clock. Creation and change stamps are audit fields: `@CreatedDate`/`@LastModifiedDate` on the memento, filled by the auditing `DateTimeProvider`. When the ID is preset (natural key), implement `Persistable` with `isNew = true` on insert; otherwise auditing sees an existing row and fills only `@LastModifiedDate`. Stamp-only inserts go through `JdbcAggregateTemplate.insert` of a memento, because auditing runs only through Spring Data.
- **"Now" for a query comes from the caller** as a port parameter (`findActive(now)`), as does a relative period resolved into an absolute range.
- **Implement only interfaces that are ports** (`@SecondaryPort`, domain repositories included); the `jdbc` package is `@SecondaryAdapter`. Spring Data interfaces in `jdbc` stay unannotated.

```java
@SecondaryAdapter
@Repository
class MemberRepositoryAdapter implements MemberRepository {

    private final MemberJdbcRepository jdbcRepository;

    @Override
    public Member save(Member member) {
        return jdbcRepository.save(MemberMemento.from(member)).toMember();
    }

    @Override
    public Optional<Member> findById(MemberId id) {
        return jdbcRepository.findById(id.value()).map(MemberMemento::toMember);
    }
}
```

## Spring Data Repository

```java
@Repository
interface MemberJdbcRepository extends
        CrudRepository<MemberMemento, UUID>,
        PagingAndSortingRepository<MemberMemento, UUID> {

    Optional<MemberMemento> findByRegistrationNumber(String registrationNumber);

    @Query("SELECT registration_number FROM members.members WHERE registration_number LIKE :prefix || '%'")
    List<String> findRegistrationNumbersStartingWith(@Param("prefix") String prefix);
}
```
