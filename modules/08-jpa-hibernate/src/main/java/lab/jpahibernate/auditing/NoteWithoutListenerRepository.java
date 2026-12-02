package lab.jpahibernate.auditing;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NoteWithoutListenerRepository extends JpaRepository<NoteWithoutListener, Long> {}
