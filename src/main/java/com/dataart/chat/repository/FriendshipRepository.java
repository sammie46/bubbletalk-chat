package com.dataart.chat.repository;

import com.dataart.chat.model.Friendship;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    @Query("SELECT f FROM Friendship f WHERE (f.userOne = :u1 AND f.userTwo = :u2) OR (f.userOne = :u2 AND f.userTwo = :u1)")
    Optional<Friendship> findExisting(@Param("u1") String u1, @Param("u2") String u2);
}