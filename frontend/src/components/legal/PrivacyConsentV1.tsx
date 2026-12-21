import Link from "next/link";

/**
 * 가입 화면의 "(필수) 개인정보 수집·이용" 항목에서 보여 주는 안내. 가입할 때 받는 정보만 간단히 적는다.
 * 자세한 내용은 개인정보처리방침. 버전은 백엔드 app.terms.privacy-collection과 같아야 한다.
 */
export function PrivacyConsentV1() {
  return (
    <>
      <p>회원 가입과 서비스 이용을 위해 아래 정보를 받아요.</p>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>항목</th>
              <th>목적</th>
              <th>보유 기간</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td>구글 또는 카카오의 회원 식별번호, 로그인 방식, 닉네임</td>
              <td>회원 확인, 로그인 유지, 프로필 표시</td>
              <td>탈퇴할 때까지</td>
            </tr>
            <tr>
              <td>약관 동의 기록(약관 종류·버전·시각)</td>
              <td>동의 사실 증명</td>
              <td>탈퇴 후 1년</td>
            </tr>
            <tr>
              <td>올린 사진과 촬영 정보(위치 정보는 지움)</td>
              <td>작례 게시, 기종 분류</td>
              <td>사진을 지우거나 탈퇴할 때까지</td>
            </tr>
          </tbody>
        </table>
      </div>
      <ul>
        <li>이메일, 실명, 전화번호, 생년월일은 받지 않아요.</li>
        <li>
          위 정보는 서비스를 제공하는 데 꼭 필요해서, 동의하지 않으면 가입할 수 없어요. 가입하지 않아도 작례는 볼 수 있어요.
        </li>
        <li>
          맡기는 곳(서버·저장소)과 이용자의 권리 등 자세한 내용은 <Link href="/privacy">개인정보처리방침</Link>에 있어요.
        </li>
      </ul>
    </>
  );
}
