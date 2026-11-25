package cm.uy1.campusconnect.student.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import cm.uy1.campusconnect.student.config.StudentProperties;
import cm.uy1.campusconnect.student.repository.StudentRepository;

class MatriculeGeneratorTest {

    private final StudentRepository repository = mock(StudentRepository.class);
    private final Clock clock = Clock.fixed(Instant.parse("2027-09-01T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void formatPadsSequence() {
        assertThat(MatriculeGenerator.format("26", 42)).isEqualTo("26CC00042");
        assertThat(MatriculeGenerator.format("26", 123456)).isEqualTo("26CC123456");
    }

    @Test
    void usesConfiguredPrefix() {
        when(repository.nextMatriculeSequence()).thenReturn(7L);
        MatriculeGenerator generator = new MatriculeGenerator(repository, new StudentProperties("25", null, null, null), clock);
        assertThat(generator.next()).isEqualTo("25CC00007");
    }

    @Test
    void defaultsToCurrentYear() {
        when(repository.nextMatriculeSequence()).thenReturn(1L);
        MatriculeGenerator generator = new MatriculeGenerator(repository, new StudentProperties(" ", null, null, null), clock);
        assertThat(generator.next()).isEqualTo("27CC00001");
        assertThat(new MatriculeGenerator(repository, new StudentProperties(null, null, null, null), clock).prefix()).isEqualTo("27");
    }
}
