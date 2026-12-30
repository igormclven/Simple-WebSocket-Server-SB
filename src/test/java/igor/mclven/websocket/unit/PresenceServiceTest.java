package igor.mclven.websocket.unit;

import static org.assertj.core.api.Assertions.assertThat;

import igor.mclven.websocket.service.PresenceService;
import org.junit.jupiter.api.Test;

class PresenceServiceTest {

    @Test
    void tracksSessionsAndListsParticipantsSortedAndUnique() {
        PresenceService presence = new PresenceService();
        presence.join("s1", "bob");
        presence.join("s2", "alice");
        presence.join("s3", "alice");

        assertThat(presence.participants()).containsExactly("alice", "bob");
        assertThat(presence.sessionCount()).isEqualTo(3);

        assertThat(presence.leave("s1")).isEqualTo("bob");
        assertThat(presence.leave("s1")).isNull();
        assertThat(presence.participants()).containsExactly("alice");
        assertThat(presence.sessionCount()).isEqualTo(2);
    }
}
